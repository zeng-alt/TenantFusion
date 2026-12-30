"""Run Render images on a single Linux runner, simulating the two public hostnames."""

import urllib.request


def image_command(service, directory, config, env, urls, password):
    # Both containers share the runner loopback for the temporary Redis and PostgreSQL.
    # Remap Workflow's local ports and replace Render's external TLS hop with loopback.
    admin = service == "admin"
    peer = urls["workflow" if admin else "admin"]
    proxy_port = "18081" if admin else "18083"
    port = "18080" if admin else "18082"
    env.update(PORT=urls[service].split(":")[-1], SERVER_PORT=port, TF_PEER_HOST="localhost",
               RENDER_ADMIN_PASSWORD=password)
    values = ["PORT", "SERVER_PORT", "SPRING_DATA_REDIS_HOST", "SPRING_DATA_REDIS_PORT",
              "INTERNAL_SERVICE_CREDENTIAL", "JWT_SECRET", "JWT_SECRET_REFRESH",
              "TF_PG_HOST", "TF_PG_USER", "TF_PG_PASSWORD", "TF_PEER_HOST"]
    if admin:
        values += ["RENDER_ADMIN_PASSWORD", "TF_TENANT_KEY"]
    command = ["docker", "run", "--rm", "--network", "host", "--memory", "512m",
               "-v", f"{env['TF_PG_CA']}:/tmp/test-ca.crt:ro", "-e", "TF_PG_CA=/tmp/test-ca.crt"]
    for name in values:
        command.extend(["-e", name])
    for name in ("nginx.conf.template", "entrypoint.sh"):
        template = (config / name).read_text()
        local = template.replace("18081", proxy_port).replace("18080", port).replace("https://$peer", peer)
        (directory / name).write_text(local)
        command.extend(["-v", f"{directory / name}:/app/{name}:ro"])
    command.append("tenantfusion-" + service + ":ci")
    return command


def verify_gateway(urls):
    for base in urls.values():
        with urllib.request.urlopen(base + "/healthz", timeout=10) as response:
            assert response.status == 200
    with urllib.request.urlopen(urls["admin"] + "/", timeout=10) as response:
        assert b"<html" in response.read().lower()
    return {"admin": urls["admin"] + "/admin", "workflow": urls["admin"] + "/camunda"}
