"""Sets up a company for a first look: apps, documents and agents. It can run again without harm."""

import json

from people import FINANCE_ADDRESS, FINANCE_SIMULATOR, KNOWLEDGE, STUDIO, TOOLS, Person, http, person, wait_for

DOCUMENTS = {
    "leave-policy.md": "# Leave policy\n\n## Paid leave\nEvery employee gets 24 days of paid leave each year.\n\n"
    "## Sick leave\nTell your manager before ten in the morning when you are sick.\n",
    "travel-policy.md": "# Travel policy\n\nBook flights in economy class for trips under six hours.\n\n"
    "## Hotels\nA hotel may cost up to 6000 INR per night.\n",
}


def connect_finance(admin: Person) -> None:
    connections = {view["name"]: view for view in admin.get(f"{TOOLS}/v1/connections")}
    if "finance" not in connections:
        login = {"method": "API_KEY", "header": "x-api-key"}
        new = {"name": "finance", "kind": "REST", "address": FINANCE_ADDRESS, "login": login}
        connections["finance"] = admin.post(f"{TOOLS}/v1/connections", new | {"secret": "finance-local-key"})
    open_api = http.get(f"{FINANCE_SIMULATOR}/openapi.json").text
    admin.post(f"{TOOLS}/v1/connections/{connections['finance']['connectionId']}/import", {"openApi": open_api})
    admin.put(f"{TOOLS}/v1/tools/payments.schedule", {"risk": "money", "returnsOutsideText": False})
    admin.put(f"{TOOLS}/v1/tools/invoices.get", {"risk": "read", "returnsOutsideText": True})


def load_policies(admin: Person) -> str:
    known = {item["name"]: item for item in admin.get(f"{KNOWLEDGE}/v1/collections")}
    if "policies" in known:
        return known["policies"]["collectionId"]
    new = {"name": "policies", "description": "Rules for everybody in the company"}
    collection_id = admin.post(f"{KNOWLEDGE}/v1/collections", new)["collection"]["collectionId"]
    for name, text in DOCUMENTS.items():
        address = f"{KNOWLEDGE}/v1/collections/{collection_id}/files"
        http.post(address, files={"file": (name, text)}, headers=admin.headers()).raise_for_status()
    wait_for(lambda: not admin.get(f"{KNOWLEDGE}/v1/collections/{collection_id}")["collection"]["isLoading"])
    return collection_id


def publish(who: Person, agent_id: str, note: str = "First version") -> dict:
    """Tests the draft, waits for the gate, and puts the version live."""
    revision = who.get(f"{STUDIO}/v1/agents/{agent_id}")["revision"]
    address = f"{STUDIO}/v1/agents/{agent_id}/versions"
    number = who.post(address, {"revision": revision, "note": note})["bundle"]["version"]

    def tested() -> dict | None:
        version = next(v for v in who.get(address) if v["bundle"]["version"] == number)
        return version if version["status"] != "TESTING" else None

    version = wait_for(tested, 120)
    assert version["status"] == "PASSED", json.dumps(version["problems"]) + json.dumps(version["report"])
    live = who.post(f"{address}/{number}/publish")
    wait_for(lambda: who.get(f"{STUDIO}/v1/agents/{agent_id}/deployment/sent"))
    return live


def create_agent(who: Person, template: str, name: str) -> str:
    return who.post(f"{STUDIO}/v1/agents", {"name": name, "templateId": template})["agentId"]


def agent_named(who: Person, short_name: str, template: str, name: str) -> str:
    """Finds the agent, or makes and publishes it."""
    for agent in who.get(f"{STUDIO}/v1/agents"):
        if agent["shortName"] == short_name:
            if agent["liveVersion"] is None:
                publish(who, agent["agentId"])
            return agent["agentId"]
    agent_id = create_agent(who, template, name)
    publish(who, agent_id)
    return agent_id


def main() -> None:
    admin = person("dev")
    admin.put(f"{STUDIO}/v1/company", {"name": "Lotus Foods"})
    person("lena").put(f"{STUDIO}/v1/company", {"name": "Nordlicht GmbH"})
    connect_finance(admin)
    load_policies(admin)
    for template, short_name, name in [
        ("invoice-checker", "invoice-checker", "Invoice checker"),
        ("policy-assistant", "policy-assistant", "Policy assistant"),
        ("finance-desk", "finance-desk", "Finance desk"),
        ("invoice-workflow", "invoice-workflow", "Fixed invoice workflow"),
        ("payment-watcher", "overdue-watcher", "Overdue invoice watcher"),
    ]:
        agent_named(admin, short_name, template, name)
        print(f"{name} is live")


if __name__ == "__main__":
    main()
