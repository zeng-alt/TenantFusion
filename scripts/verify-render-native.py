#!/usr/bin/env python3
"""Exercise the packaged backends on loopback with disposable PostgreSQL or H2 and Redis."""

import argparse
import base64
from contextlib import ExitStack, contextmanager
import http.cookiejar
import json
import os
from pathlib import Path
import secrets
import shlex
import socket
import subprocess
import tempfile
import time
import urllib.parse
import urllib.request

from render_image import image_command, verify_gateway
from render_postgres import postgres

CONFIG = Path(__file__).resolve().parents[1] / "deploy/render"
SERVICES = ("admin", "workflow")


def free_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return str(sock.getsockname()[1])


@contextmanager
def running(command, directory, log, env):
    with log.open("w") as output:
        process = subprocess.Popen(command, cwd=directory, env=env, stdout=output, stderr=subprocess.STDOUT)
        try:
            yield process
        finally:
            if process.poll() is None:
                process.terminate()
                process.wait(timeout=40)


def command_for(package, mode):
    if mode == "native":
        return [str(package / package.name), "-Xmx192m"]
    entrypoint = (CONFIG / "entrypoint.sh").read_text().replace("\\\n", " ")
    command = next(line.strip() for line in entrypoint.splitlines() if line.lstrip().startswith("java "))
    args = shlex.split(command)
    flags = args[1:args.index("-jar")]
    return [os.environ["JAVA_HOME"] + "/bin/java", *flags, "-jar", str(package / "app.jar")]


def wait_for_start(process, started, log, service):
    marker = "Started " + service.capitalize() + "Application in "
    while time.monotonic() - started < 180 and process.poll() is None:
        if marker in log.read_text(errors="replace"):
            return round(time.monotonic() - started, 2)
        time.sleep(0.1)
    raise RuntimeError(f"{service} failed to start")


def request(opener, url, body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers.update({"Authorization": "Bearer " + token, "X-Active-Tenant": "master"})
    payload = json.dumps(body).encode() if body else None
    req = urllib.request.Request(url, data=payload, headers=headers)
    with opener.open(req, timeout=20) as response:
        raw = response.read()
        if response.headers.get_content_type() == "image/png":
            assert raw.startswith(b"\x89PNG\r\n\x1a\n")
            return
        result = json.loads(raw)
        assert result["code"] == 200, (req.selector.split("?")[0], result["code"])
        return result["data"]


def verify_login(urls, redis_port, password):
    cookies = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookies))
    request(opener, urls["admin"] + "/v1/auth/captcha")
    key = next(cookie.value for cookie in cookies if cookie.name == "captcha_key")
    # Same disposable Redis fixture as verify-backend-native.py.
    redis = ["redis-cli", "-h", "127.0.0.1", "-p", redis_port, "--raw"]
    stored = subprocess.check_output([*redis, "--scan", "--pattern", "*captcha:*" + key], text=True).strip()
    code = json.loads(subprocess.check_output([*redis, "GET", stored]))
    login = urls["admin"] + "/v1/login/jwt?" + urllib.parse.urlencode({"captchaCode": code})
    token = request(opener, login, {"username": "admin", "password": password, "rememberMe": False})["accessToken"]
    request(opener, urls["admin"] + "/v1/user/detail", token=token)
    menus = request(opener, urls["admin"] + "/v1/menu/resource/tree", token=token)
    assert any(menu.get("children") for menu in menus), "Expected nested admin menus"
    request(opener, urls["workflow"] + "/v1/workflow/tasks?pageNo=1&pageSize=10", token=token)
    for view in ("done", "copied"):
        path = urls["workflow"] + "/v1/workflow/mine/" + view
        page = request(opener, path + "?pageNo=2&pageSize=7&name=test&initiator=admin", token=token)
        assert (page["pageNum"], page["pageSize"]) == (2, 7), f"Pagination not bound for {view}"
        assert isinstance(page["pageData"], list), f"Missing rows for {view}"
    return request(opener, urls["workflow"] + "/v1/business", token=token)


def start_pair(packages, folder, mode, iteration, session, password):
    urls = {s: "http://127.0.0.1:" + free_port() for s in SERVICES}
    times = []
    with ExitStack() as stack:
        for service in SERVICES:
            directory = folder / service
            directory.mkdir(exist_ok=True)
            profile = directory / (service + ".yml")
            profile.write_text((CONFIG / profile.name).read_text().replace("file:/app/", CONFIG.as_uri() + "/"))
            env = dict(session, ADMIN_BASE_URL=urls["admin"], WORKFLOW_EVENT_URL=urls["workflow"],
                       SERVER_PORT=urls[service].split(":")[-1],
                       SPRING_CONFIG_ADDITIONAL_LOCATION=(CONFIG / "application-render.yml").as_uri() + "," + profile.as_uri())
            if "TF_PG_CA" in session:
                env.update(TF_PG_DATABASE="tf_" + service, TF_PG_USER="tf_" + service)
                env["SPRING_CONFIG_ADDITIONAL_LOCATION"] += "," + (CONFIG / "postgres.yml").as_uri()
                if service == "admin":
                    env["SPRING_CONFIG_ADDITIONAL_LOCATION"] += "," + (CONFIG / "postgres-admin.yml").as_uri()
            if service == "admin" and mode != "image":
                hashed = subprocess.check_output(["htpasswd", "-niBC", "10", "admin"], input=password + "\n", text=True)
                env["RENDER_PASSWORD_HASH"] = "{bcrypt}" + hashed.strip().split(":", 1)[1]
            log = directory / f"run-{iteration}.log"
            if mode == "image":
                command = image_command(service, directory, CONFIG, env, urls, password)
            else:
                command = command_for(packages / service, mode)
            started = time.monotonic()
            child = stack.enter_context(running(command, directory, log, env))
            times.append(wait_for_start(child, started, log, service))
            print(mode, iteration, service, times[-1], "seconds")
        deadline = time.monotonic() + 50
        while time.monotonic() < deadline:
            if "多租户混合模式校验通过" in log.read_text(errors="replace") or child.poll() is not None:
                break
            time.sleep(0.25)
        api = verify_gateway(urls) if mode == "image" else urls
        businesses = verify_login(api, session["SPRING_DATA_REDIS_PORT"], password)
        assert businesses, "Missing example business"
        print("Verified PNG, login, profile, menus, tasks, done, copied and business list")
    files = {db.name for db in folder.glob("*/data/*.mv.db")}
    if "TF_PG_CA" in session:
        assert not files, files
    else:
        assert {"admin.mv.db", "tenant_store.mv.db", "tenant_tdb.mv.db", "workflow.mv.db"} <= files, files
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as output:
            print(f"| {mode} | {iteration} | {times[0]} | {times[1]} |", file=output)
    return businesses


def verify(packages, folder, mode, use_postgres):
    password = secrets.token_hex(16)
    port = free_port()
    session = dict(os.environ, SPRING_PROFILES_ACTIVE="dev,render", SERVER_ADDRESS="127.0.0.1",
                   SPRING_DATA_REDIS_HOST="127.0.0.1", SPRING_DATA_REDIS_PORT=port,
                   INTERNAL_SERVICE_CREDENTIAL=secrets.token_hex(64),
                   TF_TENANT_KEY=base64.b64encode(secrets.token_bytes(32)).decode(),
                   JWT_SECRET=base64.b64encode(secrets.token_bytes(128)).decode(),
                   JWT_SECRET_REFRESH=base64.b64encode(secrets.token_bytes(256)).decode())
    command = ["redis-server", "--bind", "127.0.0.1", "--port", port, "--save", "", "--appendonly", "no"]
    with ExitStack() as stack:
        stack.enter_context(running(command, folder, folder / "redis.log", os.environ))
        if use_postgres:
            session.update(stack.enter_context(postgres(folder, free_port())))
        first = start_pair(packages, folder, mode, 1, session, password)
        second = start_pair(packages, folder, mode, 2, session, password)
        assert first == second, "Example business changed across restart"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("packages", type=Path)
    parser.add_argument("--mode", choices=["jvm", "native", "image", "both"], default="both")
    parser.add_argument("--postgres", action="store_true")
    args = parser.parse_args()
    if args.mode == "image" and not args.postgres:
        parser.error("Image tests require --postgres")
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as output:
            print("| Mode | Run | Admin (s) | Workflow (s) |\n|---|---:|---:|---:|", file=output)
    for mode in (["jvm", "native"] if args.mode == "both" else [args.mode]):
        with tempfile.TemporaryDirectory() as temp:
            try:
                verify(args.packages.resolve(), Path(temp), mode, args.postgres)
            except Exception:
                for log in Path(temp).glob("*/run-*.log"):
                    messages = [line for line in log.read_text(errors="replace").splitlines()
                                if " ERROR " in line or line.startswith(("Caused by:", "Exception", "Error:", "Fatal"))]
                    for line in messages[-6:]:
                        if not any(word in line.lower() for word in ("secret", "token", "credential", "password")):
                            print(log.name, line[:300])
                raise


if __name__ == "__main__":
    main()
