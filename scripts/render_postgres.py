"""Disposable PostgreSQL with the same database owners and verified TLS as Neon."""

from contextlib import contextmanager
from pathlib import Path
import secrets
import subprocess


@contextmanager
def postgres(folder: Path, port: str):
    cluster = folder / "pg"
    certificate = folder / "server.crt"
    key = folder / "server.key"
    password = secrets.token_hex(24)
    # The local socket is private to TemporaryDirectory. TCP clients must use SCRAM.
    subprocess.run(["initdb", "-D", cluster, "-U", "postgres", "-A", "trust",
                    "--locale=C", "-E", "UTF8"], check=True, stdout=subprocess.DEVNULL)
    (cluster / "pg_hba.conf").write_text(
        "local all all trust\nhostssl all all 127.0.0.1/32 scram-sha-256\n")
    subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1",
                    "-subj", "/CN=127.0.0.1", "-addext", "subjectAltName=IP:127.0.0.1",
                    "-out", certificate, "-keyout", key], check=True, stderr=subprocess.DEVNULL)
    key.chmod(0o600)
    with (cluster / "postgresql.conf").open("a") as output:
        print(f"ssl=on\nssl_cert_file='{certificate}'\nssl_key_file='{key}'", file=output)
    ctl = ["pg_ctl", "-D", cluster, "-w"]
    subprocess.run([*ctl, "-l", folder / "pg.log", "-o", f"-h 127.0.0.1 -p {port} -k {folder}", "start"],
                   check=True)
    try:
        sql = ["psql", "-X", "-q", "-v", "ON_ERROR_STOP=1", "-h", folder, "-p", port, "-U", "postgres"]
        subprocess.run(sql, input=f"""
            CREATE ROLE tf_admin LOGIN PASSWORD '{password}';
            CREATE ROLE tf_workflow LOGIN PASSWORD '{password}';
            CREATE DATABASE tf_admin OWNER tf_admin;
            CREATE DATABASE tf_tenants OWNER tf_admin;
            CREATE DATABASE tf_demo OWNER tf_admin;
            CREATE DATABASE tf_workflow OWNER tf_workflow;
        """, text=True, check=True)
        yield dict(TF_PG_HOST="127.0.0.1:" + port, TF_PG_PASSWORD=password, TF_PG_CA=str(certificate))
        for database in ("tf_admin", "tf_tenants", "tf_demo", "tf_workflow"):
            count = subprocess.check_output([*sql, "-d", database, "-Atc",
                "SELECT count(*) FROM pg_tables WHERE schemaname='public'"], text=True)
            assert int(count) > 0, f"No tables in {database}"
            print(database, count.strip(), "public tables")
    finally:
        subprocess.run([*ctl, "stop", "-m", "fast"], check=True)
