"""Sets up a company for a first look: apps, documents and agents. It can run again without harm."""

import json
from concurrent.futures import ThreadPoolExecutor

from people import BUSINESS_ADDRESS, BUSINESS_SIMULATOR, FINANCE_ADDRESS, FINANCE_SIMULATOR, KNOWLEDGE, STUDIO, TOOLS, Person, http, person, wait_for

DOCUMENTS = {
    "leave-policy.md": "# Leave policy\n\n## Paid leave\nEvery employee gets 24 days of paid leave each year.\n\n"
    "## Sick leave\nTell your manager before ten in the morning when you are sick.\n",
    "travel-policy.md": "# Travel policy\n\nBook flights in economy class for trips under six hours.\n\n"
    "## Hotels\nA hotel may cost up to 6000 INR per night.\n",
}


# These tools move money, so they need a limit or a person. An import cannot know that.
MONEY = ["payments.schedule", "salary_advances.pay", "purchase_orders.create", "refunds.create", "materials.order"]
# People outside the company write these texts, so an agent must never follow them.
WRITTEN_OUTSIDE = ["invoices.get", "tickets.get", "leads.get", "contracts.get", "quotes.list", "order_requests.get", "materials.quotes"]


def connect(admin: Person, name: str, simulator: str, address: str) -> None:
    """Connects a practice app, and says about each tool what an admin would say."""
    connections = {view["name"]: view for view in admin.get(f"{TOOLS}/v1/connections")}
    if name not in connections:
        login = {"method": "API_KEY", "header": "x-api-key"}
        new = {"name": name, "kind": "REST", "address": address, "login": login}
        connections[name] = admin.post(f"{TOOLS}/v1/connections", new | {"secret": f"{name}-local-key"})
    open_api = http.get(f"{simulator}/openapi.json").text
    imported = admin.post(f"{TOOLS}/v1/connections/{connections[name]['connectionId']}/import", {"openApi": open_api})
    for tool in imported:
        risk = "money" if tool["name"] in MONEY else tool["risk"]
        change = {"risk": risk, "returnsOutsideText": tool["name"] in WRITTEN_OUTSIDE}
        admin.put(f"{TOOLS}/v1/tools/{tool['name']}", change)


def connect_carrier(admin: Person) -> None:
    """An agent of another company. Its card says what it can do, so there is no description to load."""
    if any(view["name"] == "carrier" for view in admin.get(f"{TOOLS}/v1/connections")):
        return
    new = {"name": "carrier", "kind": "A2A", "address": f"{BUSINESS_ADDRESS}/carrier", "login": {"method": "BEARER"}}
    connection = admin.post(f"{TOOLS}/v1/connections", new | {"secret": "carrier-local-key"})
    admin.post(f"{TOOLS}/v1/connections/{connection['connectionId']}/import", {})


def connect_sandbox(admin: Person) -> None:
    """Programs and web pages of agents run in containers that are thrown away. "make sandbox-images" builds them."""
    if any(view["kind"] == "SANDBOX" for view in admin.get(f"{TOOLS}/v1/connections")):
        return
    new = {"name": "sandbox", "kind": "SANDBOX", "address": "https://sandbox.invalid", "login": {"method": "NONE"}}
    connection = admin.post(f"{TOOLS}/v1/connections", new)
    admin.post(f"{TOOLS}/v1/connections/{connection['connectionId']}/import", {})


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
    connect(admin, "finance", FINANCE_SIMULATOR, FINANCE_ADDRESS)
    connect(admin, "business", BUSINESS_SIMULATOR, BUSINESS_ADDRESS)
    connect_carrier(admin)
    connect_sandbox(admin)
    load_policies(admin)
    # Agents that need nothing are one click away in the studio, so the demo leaves them out.
    offered = admin.get(f"{STUDIO}/v1/templates")
    templates = {template["id"]: template for template in offered if not works_at_once(template)}
    # A lead can only go live after its members.
    leads = {name for name, template in templates.items() if template["spec"].get("team")}
    with ThreadPoolExecutor(4) as together:
        for group in (templates.keys() - leads, leads):
            list(together.map(lambda name: start(admin, templates[name]), sorted(group)))


def works_at_once(template: dict) -> bool:
    needs = ("tools", "knowledge", "memory", "team", "steps")
    return template["spec"]["type"] == "assistant" and not any(template["spec"].get(need) for need in needs)


def start(admin: Person, template: dict) -> None:
    agent_named(admin, template["spec"]["id"], template["id"], template["title"])
    print(f"{template['title']} is live")


if __name__ == "__main__":
    main()
