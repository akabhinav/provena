#!/usr/bin/env python3
"""Runs all Provena services on a laptop, next to the building blocks from infra.compose.yaml.

Usage: tools/local.py start | stop | restart | crash | status [NAME ...], or: secrets
It needs only Python. Secrets are made once and kept in deploy/local/data/secrets.env.
"""

import base64
import os
import secrets
import signal
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "deploy/local/data"
SIMULATORS = ["uv", "run", "--project", str(ROOT / "tests/simulators"), "uvicorn", "--no-access-log"]
KNOWLEDGE = ["uv", "run", "--project", str(ROOT / "services/knowledge"), "uvicorn", "--no-access-log"]
START_SECONDS = 120
STUDIO = ROOT / "apps/studio-web/.next/standalone/server.js"


def java(name: str) -> list[str]:
    """The jar must be built first, with "make build"."""
    jars = list((ROOT / f"services/{name}/target").glob(f"{name}-*.jar"))
    if not jars:
        sys.exit(f"{name} is not built yet. Run: make build")
    return ["java", "-Xmx512m", "-XX:TieredStopAtLevel=1", "-jar", str(jars[0])]


# Name: (command, address that answers when the service is ready)
SERVICES = {
    "model-simulator": (lambda: [*SIMULATORS, "simulators.model:app", "--port", "9100"], ":9100/openapi.json"),
    "finance-simulator": (lambda: [*SIMULATORS, "simulators.finance:app", "--port", "9200"], ":9200/openapi.json"),
    "business-simulator": (lambda: [*SIMULATORS, "simulators.business:app", "--port", "9300"], ":9300/openapi.json"),
    "model-gateway": (lambda: java("model-gateway"), ":8083/actuator/health/readiness"),
    "tool-gateway": (lambda: java("tool-gateway"), ":8082/actuator/health/readiness"),
    "knowledge": (lambda: [*KNOWLEDGE, "--factory", "knowledge.app:create_app", "--port", "8084"], ":8084/health"),
    "sandbox-manager": (lambda: java("sandbox-manager"), ":8085/actuator/health/readiness"),
    "agent-runtime": (lambda: java("agent-runtime"), ":8081/actuator/health/readiness"),
    "studio-api": (lambda: java("studio-api"), ":8080/actuator/health/readiness"),
    "studio-web": (lambda: ["node", str(STUDIO)], ":3000/icon.svg"),
}


def openssl(*arguments: str, data: bytes = b"") -> bytes:
    return subprocess.run(["openssl", *arguments], input=data, capture_output=True, check=True).stdout


def read_secrets() -> dict[str, str]:
    """Makes secrets for this laptop once. They are never committed."""
    file = DATA / "secrets.env"
    if not file.exists():
        DATA.mkdir(parents=True, exist_ok=True)
        private = openssl("genpkey", "-algorithm", "ed25519", "-outform", "DER")
        public = openssl("pkey", "-inform", "DER", "-pubout", "-outform", "DER", data=private)
        values = {
            "INTERNAL_SECRET": secrets.token_hex(32),
            "SECRETS_MASTER_KEY": base64.b64encode(secrets.token_bytes(32)).decode(),
            "SIGNING_PRIVATE_KEY": base64.b64encode(private).decode(),
            "SIGNING_PUBLIC_KEY": base64.b64encode(public).decode(),
            "AUTH_SECRET": secrets.token_hex(32),
        }
        file.touch(mode=0o600)
        file.write_text("".join(f"{name}={value}\n" for name, value in values.items()))
    return dict(line.split("=", 1) for line in file.read_text().splitlines())


def environment() -> dict[str, str]:
    """Local settings. Anything that you set yourself wins, for example ANTHROPIC_API_KEY."""
    simulator = {
        "SECOND_PROVIDER_URL": "http://localhost:9100/v1",
        "SECOND_PROVIDER_API_KEY": "local",
        "SECOND_PROVIDER_FAST_MODEL": "simulated-fast",
        "SECOND_PROVIDER_BALANCED_MODEL": "simulated-balanced",
        "SECOND_PROVIDER_DEEP_MODEL": "simulated-deep",
        "SECOND_PROVIDER_INPUT_PRICE": "1",
        "SECOND_PROVIDER_OUTPUT_PRICE": "4",
        "EMBEDDING_URL": "http://localhost:9100/v1",
        "EMBEDDING_MODEL": "simulated-words",
        "LOWEST_LIKENESS": "0.2",
        "TRUSTED_HOSTS": "localhost",
        "STORAGE_FOLDER": str(DATA / "objects"),
        "SANDBOX_PROXY_HOST": "host.docker.internal",
        "SANDBOX_CODE_IMAGE": "provena/sandbox-code",
        "AUTH_CLIENT_SECRET": "studio-web-local-secret",
    }
    return simulator | {"NO_PROXY": "localhost,127.0.0.1"} | os.environ | read_secrets()


def is_ready(address: str) -> bool:
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    try:
        with opener.open(f"http://localhost{address}", timeout=2) as answer:
            return answer.status == 200
    except (urllib.error.URLError, OSError):
        return False


def pid_of(name: str) -> int | None:
    file = DATA / f"{name}.pid"
    if not file.exists():
        return None
    pid = int(file.read_text())
    try:
        # A program that this script started and that has ended must be collected first.
        os.waitpid(pid, os.WNOHANG)
    except ChildProcessError:
        pass
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return None
    return pid


def start(names: list[str]) -> None:
    settings = environment()
    for name in names:
        if pid_of(name):
            continue
        if is_ready(SERVICES[name][1]):
            sys.exit(f"Another {name} already runs here, perhaps in a container. Stop it first with: make down")
        with (DATA / f"{name}.log").open("ab") as log:
            process = subprocess.Popen(
                SERVICES[name][0](), env=settings, cwd=ROOT, stdout=log, stderr=log, start_new_session=True
            )
        (DATA / f"{name}.pid").write_text(str(process.pid))
    end = time.monotonic() + START_SECONDS
    for name in names:
        while not is_ready(SERVICES[name][1]):
            if pid_of(name) is None or time.monotonic() > end:
                sys.exit(f"{name} did not start. Read {DATA / name}.log")
            time.sleep(0.5)
        print(f"{name} is ready")


def stop(names: list[str], how: signal.Signals = signal.SIGTERM) -> None:
    for name in names:
        pid = pid_of(name)
        if pid:
            os.killpg(pid, how)
            for _ in range(100):
                if pid_of(name) is None:
                    break
                time.sleep(0.2)
        (DATA / f"{name}.pid").unlink(missing_ok=True)


def main() -> None:
    command, chosen = (sys.argv[1] if len(sys.argv) > 1 else "status"), sys.argv[2:]
    names = chosen or list(SERVICES)
    if command == "start":
        start(names)
    elif command == "stop":
        stop(names)
    elif command == "restart":
        stop(names)
        start(names)
    elif command == "crash":
        stop(names, signal.SIGKILL)
    elif command == "secrets":
        read_secrets()
    elif command == "status":
        for name in names:
            print(f"{name}: {'ready' if is_ready(SERVICES[name][1]) else 'not running'}")
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
