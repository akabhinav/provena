#!/usr/bin/env python3
"""Saves the API description of every running service, so that a change of an API shows in the review."""

import json
import urllib.request
from pathlib import Path

FOLDER = Path(__file__).resolve().parents[1] / "contracts"
PORTS = {"studio-api": 8080, "agent-runtime": 8081, "tool-gateway": 8082, "model-gateway": 8083, "sandbox-manager": 8085}


def main() -> None:
    addresses = {name: f"http://localhost:{port}/openapi" for name, port in PORTS.items()}
    addresses["knowledge"] = "http://localhost:8084/openapi"
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    for name, address in addresses.items():
        with opener.open(address, timeout=20) as answer:
            contract = json.load(answer)
        contract["info"]["title"] = name
        contract.pop("servers", None)
        text = json.dumps(contract, indent=2, sort_keys=True, ensure_ascii=False)
        (FOLDER / f"{name}.openapi.json").write_text(text + "\n")
        print(f"{name}: {len(contract['paths'])} addresses")


if __name__ == "__main__":
    main()
