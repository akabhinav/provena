#!/usr/bin/env python3
"""Runs all Provena services on a laptop, next to the building blocks from infra.compose.yaml.

Usage: tools/local.py start | stop | restart | crash | status [NAME ...]
       tools/local.py secrets | service-keys | set-key NAME | check-models
It needs only Python. Secrets are made once and kept in deploy/local/data/secrets.env.
"service-keys" only prints fresh keys with which the services sign their calls, for a real installation.
"set-key SARVAM_API_KEY" asks for the key of a model provider and keeps it with the other secrets of this machine.
"check-models" asks each real model a few small questions, to see that its key and settings work.
"""

import base64
import getpass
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
PROVIDER_KEY = "_API_KEY"
# These services call others, so each has a key of its own. The other services only check keys.
CALLING = ["studio-api", "agent-runtime", "tool-gateway", "knowledge"]
STUDIO = ROOT / "apps/studio-web/.next/standalone/server.js"


def java(name: str) -> list[str]:
    """The jar must be built first, with "make build"."""
    jars = list((ROOT / f"services/{name}/target").glob(f"{name}-*.jar"))
    if not jars:
        sys.exit(f"{name} is not built yet. Run: make build")
    # More carriers, or a burst of work on a cold start can stop everything. deploy/images/java.Dockerfile says why.
    return ["java", "-Xmx512m", "-XX:TieredStopAtLevel=1", "-Djdk.virtualThreadScheduler.parallelism=64", "-jar", str(jars[0])]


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


def key_pair(*kind: str) -> tuple[str, str]:
    """A private and a public key, in DER and base64. Java reads private keys only in the PKCS 8 format."""
    made = openssl("genpkey", *kind, "-outform", "DER")
    private = openssl("pkcs8", "-topk8", "-nocrypt", "-inform", "DER", "-outform", "DER", data=made)
    public = openssl("pkey", "-inform", "DER", "-pubout", "-outform", "DER", data=private)
    return base64.b64encode(private).decode(), base64.b64encode(public).decode()


def key_name(service: str) -> str:
    return "INTERNAL_KEY_" + service.upper().replace("-", "_")


def service_keys() -> dict[str, str]:
    """A private key for each service that calls others, and one list of all public keys."""
    pairs = {name: key_pair("-algorithm", "EC", "-pkeyopt", "ec_paramgen_curve:P-256") for name in CALLING}
    keys = {key_name(name): private for name, (private, _) in pairs.items()}
    return keys | {"INTERNAL_PUBLIC_KEYS": ",".join(f"{name}={public}" for name, (_, public) in pairs.items())}


def signing_keys() -> dict[str, str]:
    private, public = key_pair("-algorithm", "ed25519")
    return {"SIGNING_PRIVATE_KEY": private, "SIGNING_PUBLIC_KEY": public}


def read_secrets() -> dict[str, str]:
    """Makes the secrets that this laptop does not have yet. They are never committed."""
    file = DATA / "secrets.env"
    values = dict(line.split("=", 1) for line in file.read_text().splitlines()) if file.exists() else {}
    makers = {
        "SECRETS_MASTER_KEY": lambda: {"SECRETS_MASTER_KEY": base64.b64encode(secrets.token_bytes(32)).decode()},
        "AUTH_SECRET": lambda: {"AUTH_SECRET": secrets.token_hex(32)},
        "SIGNING_PRIVATE_KEY": signing_keys,
        "INTERNAL_PUBLIC_KEYS": service_keys,
    }
    missing = [make for name, make in makers.items() if name not in values]
    for make in missing:
        values |= make()
    if missing:
        write_secrets(values)
    return values


def write_secrets(values: dict[str, str]) -> None:
    file = DATA / "secrets.env"
    DATA.mkdir(parents=True, exist_ok=True)
    file.touch(mode=0o600)
    file.write_text("".join(f"{name}={value}\n" for name, value in values.items()))


def set_key(name: str) -> None:
    """Asks for the key, so that it never stands in the history of the shell. An empty answer removes it."""
    if not name.endswith(PROVIDER_KEY):
        sys.exit(f"The name must end with {PROVIDER_KEY}, for example SARVAM_API_KEY")
    key = getpass.getpass(f"{name} (hidden while you type; leave it empty to remove the key): ").strip()
    if any(letter.isspace() for letter in key):
        sys.exit("A key has no spaces. Nothing was changed")
    others = {known: value for known, value in read_secrets().items() if known != name}
    write_secrets(others | ({name: key} if key else {}))
    print(f"{name} is {'saved' if key else 'removed'}. Now run: python3 tools/local.py restart model-gateway")


def check_models() -> None:
    """Runs RealModelTest, which uses the same code and settings as the gateway. It costs a tiny amount of money."""
    command = ["mvn", "-B", "-ntp", "-q", "-pl", "services/model-gateway", "-am", "test"]
    chosen = ["-Dtest=RealModelTest", "-Dsurefire.failIfNoSpecifiedTests=false", "-Dspotless.check.skip"]
    settings = environment() | {"CHECK_REAL_MODELS": "true"}
    sys.exit(subprocess.run([*command, *chosen], cwd=ROOT, env=settings).returncode)


def environment_of(service: str, settings: dict[str, str]) -> dict[str, str]:
    """Each service gets only its own key, as in production. Only the model gateway gets the keys of providers."""
    others = {name: value for name, value in settings.items() if not name.startswith("INTERNAL_KEY_")}
    if service != "model-gateway":
        others = {name: value for name, value in others.items() if not name.endswith(PROVIDER_KEY)}
    return others | {"INTERNAL_PRIVATE_KEY": settings.get(key_name(service), "")}


def environment() -> dict[str, str]:
    """Local settings. Anything that you set yourself wins, for example ANTHROPIC_API_KEY."""
    simulator = {
        "SECOND_PROVIDER_URL": "http://localhost:9100/v1",
        "SECOND_PROVIDER_API_KEY": "local",
        "SECOND_PROVIDER_TITLE": "Practice model",
        "SECOND_PROVIDER_IS_PRACTICE": "false" if "SECOND_PROVIDER_URL" in os.environ else "true",
        "SECOND_PROVIDER_FAST_MODEL": "simulated-fast",
        "SECOND_PROVIDER_BALANCED_MODEL": "simulated-balanced",
        "SECOND_PROVIDER_DEEP_MODEL": "simulated-deep",
        "SECOND_PROVIDER_INPUT_PRICE": "1",
        "SECOND_PROVIDER_OUTPUT_PRICE": "4",
        "EMBEDDING_URL": "http://localhost:9100/v1",
        "EMBEDDING_MODEL": "simulated-words",
        "LOWEST_LIKENESS": "0.2",
        "TRUSTED_HOSTS": "localhost",
        "WHATSAPP_URL": "http://localhost:9300/whatsapp",
        "STORAGE_FOLDER": str(DATA / "objects"),
        "SANDBOX_PROXY_HOST": "sandbox-exit",
        "SANDBOX_MODEL_URL": "http://localhost:8083/sandbox",
        "SANDBOX_TOOLS_URL": "http://localhost:8082/sandbox",
        "SANDBOX_CODE_IMAGE": "provena/sandbox-code",
        "AUTH_CLIENT_SECRET": "studio-web-local-secret",
        "PEOPLE_CLIENT_SECRET": "studio-people-local-secret",
    }
    return simulator | {"NO_PROXY": "localhost,127.0.0.1"} | read_secrets() | os.environ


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
                SERVICES[name][0](), env=environment_of(name, settings), cwd=ROOT, stdout=log, stderr=log, start_new_session=True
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
    elif command == "set-key" and len(chosen) == 1:
        set_key(chosen[0])
    elif command == "check-models":
        check_models()
    elif command == "service-keys":
        print("\n".join(f"{name}={value}" for name, value in service_keys().items()))
    elif command == "status":
        for name in names:
            print(f"{name}: {'ready' if is_ready(SERVICES[name][1]) else 'not running'}")
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
