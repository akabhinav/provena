#!/usr/bin/env python3
"""Tests an agent of Provena from a build pipeline, and fails if it is not good enough.

It needs PROVENA_URL (the address of the studio service) and PROVENA_KEY (Quality, Build pipeline).
"""

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path
from xml.etree import ElementTree

PAUSE_SECONDS = 5
TRIES = 5


def main() -> int:
    options = _read_options()
    body: dict = {"note": options.note[:500]}
    if options.spec:
        body["spec"] = json.loads(Path(options.spec).read_text(encoding="utf-8"))
    version = _call("POST", "/v1/hooks/pipeline/tests", body)["version"]
    print(f"Version {version} is being tested")
    end = time.monotonic() + options.minutes * 60
    while (result := _call("GET", f"/v1/hooks/pipeline/tests/{version}"))["status"] == "TESTING":
        if time.monotonic() > end:
            print(f"The tests took longer than {options.minutes} minutes")
            return 2
        time.sleep(PAUSE_SECONDS)
    if options.junit:
        _write_junit(result, options.junit)
    return _report(result)


def _read_options() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Tests an agent of Provena")
    parser.add_argument("--note", required=True, help="what changed, for example the commit")
    parser.add_argument("--spec", help="a JSON file with the design. Without it, the draft in the studio is tested")
    parser.add_argument("--junit", help="where to write the results for the pipeline")
    parser.add_argument("--minutes", type=int, default=30, help="how long to wait at most")
    return parser.parse_args()


def _call(method: str, path: str, body: dict | None = None) -> dict:
    """A short failure of the network must not break a build. A clear no is not asked again."""
    request = urllib.request.Request(  # noqa: S310
        _setting("PROVENA_URL").rstrip("/") + path,
        method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={"Authorization": f"Bearer {_setting('PROVENA_KEY')}", "Content-Type": "application/json"},
    )
    for attempt in range(1, TRIES + 1):
        try:
            with urllib.request.urlopen(request, timeout=60) as answer:  # noqa: S310
                return json.load(answer)
        except urllib.error.HTTPError as refusal:
            # A second start could begin a second test, so only reading is tried again.
            if method == "GET" and refusal.code >= 500 and attempt < TRIES:
                time.sleep(PAUSE_SECONDS * attempt)
                continue
            sys.exit(f"Provena said no: {_reason(refusal)}")
        except OSError as failure:
            if method == "GET" and attempt < TRIES:
                time.sleep(PAUSE_SECONDS * attempt)
                continue
            sys.exit(f"Provena cannot be reached: {failure}")
    raise AssertionError("The last try always ends above")


def _reason(refusal: urllib.error.HTTPError) -> str:
    text = refusal.read().decode(errors="replace")
    try:
        return json.loads(text)["message"]
    except (ValueError, KeyError, TypeError):
        return f"{refusal.code} {text[:200]}"


def _setting(name: str) -> str:
    value = os.environ.get(name)
    if not value:
        sys.exit(f"Set {name} first")
    return value


def _report(result: dict) -> int:
    for case in result["cases"]:
        mark = "ok  " if case["passed"] == case["runs"] else "BAD "
        print(f"{mark} {case['name']}: {case['passed']} of {case['runs']} runs went well")
        for problem in case["problems"]:
            print(f"       {problem}")
    is_good = result["status"] in ("PASSED", "PUBLISHED")
    print(f"\nVersion {result['version']} is {'good enough to publish' if is_good else 'not good enough yet'}")
    for problem in result["problems"]:
        print(f"- {problem}")
    return 0 if is_good else 1


def _write_junit(result: dict, path: str) -> None:
    """A case that is not critical may fail sometimes. The gate decides, so it stands as a test of its own."""
    suite = ElementTree.Element("testsuite", name=f"Agent, version {result['version']}")
    for case in result["cases"]:
        test = ElementTree.SubElement(suite, "testcase", name=case["name"], classname="provena")
        if case["passed"] < case["runs"]:
            text = "\n".join(case["problems"])
            kind = "failure" if case["isCritical"] else "system-out"
            ElementTree.SubElement(test, kind).text = text
    gate = ElementTree.SubElement(suite, "testcase", name="Good enough to publish", classname="provena")
    if result["problems"]:
        ElementTree.SubElement(gate, "failure").text = "\n".join(result["problems"])
    ElementTree.ElementTree(suite).write(path, encoding="utf-8", xml_declaration=True)


if __name__ == "__main__":
    sys.exit(main())
