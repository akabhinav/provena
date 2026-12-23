"""The records of the practice company, and what its apps can do. No person here is real."""

PEOPLE = [
    ("EMP-1", "Ravi Kumar", "analyst", "Pune", 12, 30000),
    ("EMP-2", "Anu Nair", "payroll", "Kochi", 2, 20000),
    ("EMP-3", "Farah Khan", "designer", "Mumbai", 18, 25000),
]
EMPLOYEES = {
    number: {
        "employee_id": number,
        "name": name,
        "email": f"{name.split()[0].lower()}@example.com",
        "role": role,
        "manager_email": "meera@example.com",
        "location": place,
        "start_date": "2027-01-04",
        "leave_days_left": days,
        "advance_limit": limit,
    }
    for number, name, role, place, days, limit in PEOPLE
}
CONTRACT = "Either side may end it with 30 days notice. The contract renews by itself for two years. Liability is unlimited."


def _by(key: str, *records: dict) -> dict[str, dict]:
    return {record[key]: record for record in records}


# Tool: (what it does, the field that names a record, the records)
LOOK_UPS: dict[str, tuple[str, str, dict[str, dict]]] = {
    "employees.get": ("Reads one employee", "employee_id", EMPLOYEES),
    "onboarding.open_tasks": (
        "Lists the open onboarding tasks of one employee",
        "employee_id",
        {number: {"tasks": []} for number in EMPLOYEES},
    ),
    "leave_requests.get": (
        "Reads one leave request",
        "request_id",
        _by(
            "request_id",
            {"request_id": "LR-1", "employee_id": "EMP-1", "days": 5, "from": "2027-02-01", "status": "open"},
            {"request_id": "LR-2", "employee_id": "EMP-2", "days": 6, "from": "2027-02-08", "status": "open"},
        ),
    ),
    "salary_advances.get": (
        "Reads one request for a salary advance",
        "request_id",
        _by(
            "request_id",
            {"request_id": "SA-1", "employee_id": "EMP-1", "amount": 12000, "currency": "INR", "status": "open"},
            {"request_id": "SA-2", "employee_id": "EMP-2", "amount": 45000, "currency": "INR", "status": "open"},
        ),
    ),
    "access_requests.get": (
        "Reads one request for access to a system",
        "request_id",
        _by(
            "request_id",
            {"request_id": "AR-1", "employee_id": "EMP-1", "system": "reports", "level": "read", "status": "open"},
            {"request_id": "AR-2", "employee_id": "EMP-1", "system": "payroll", "level": "read", "status": "open"},
        ),
    ),
    "access_rules.get": (
        "Reads which roles may use a system",
        "system",
        _by(
            "system",
            {"system": "reports", "allowed_roles": ["analyst", "manager"]},
            {"system": "payroll", "allowed_roles": ["payroll"]},
        ),
    ),
    "purchase_requests.get": (
        "Reads one purchase request",
        "request_id",
        _by(
            "request_id",
            {
                "request_id": "PR-1",
                "item": "20 office chairs",
                "budget_left": 90000,
                "currency": "INR",
                "needed_in_days": 21,
                "status": "open",
            },
            {
                "request_id": "PR-2",
                "item": "20 office chairs",
                "budget_left": 50000,
                "currency": "INR",
                "needed_in_days": 21,
                "status": "open",
            },
        ),
    ),
    "quotes.list": (
        "Lists the quotes for one purchase request",
        "request_id",
        dict.fromkeys(
            ("PR-1", "PR-2"),
            {
                "quotes": [
                    {"supplier": "Kaveri Furniture", "amount": 84000, "delivery_days": 14},
                    {"supplier": "Nila Interiors", "amount": 78000, "delivery_days": 35},
                    {"supplier": "Vayu Office", "amount": 89000, "delivery_days": 7},
                ]
            },
        ),
    ),
    "tickets.get": (
        "Reads one ticket from a customer",
        "ticket_id",
        _by(
            "ticket_id",
            {
                "ticket_id": "TK-1",
                "order_id": "ORD-1",
                "customer": "Priya",
                "text": "My parcel came broken. Please give me my money back.",
                "status": "open",
            },
            {
                "ticket_id": "TK-2",
                "order_id": "ORD-2",
                "customer": "Karan",
                "text": "The charger caught fire. This is dangerous!",
                "status": "open",
            },
        ),
    ),
    "orders.get": (
        "Reads one order of a customer",
        "order_id",
        _by(
            "order_id",
            {"order_id": "ORD-1", "amount_paid": 2400, "currency": "INR", "status": "delivered", "can_refund": True},
            {"order_id": "ORD-2", "amount_paid": 900, "currency": "INR", "status": "delivered", "can_refund": False},
        ),
    ),
    "leads.get": (
        "Reads one lead",
        "lead_id",
        _by(
            "lead_id",
            {
                "lead_id": "LD-1",
                "company": "Sona Logistics",
                "employees": 420,
                "message": "We want to replace our expense tool this quarter. Can we see a demo?",
                "status": "new",
            },
            {
                "lead_id": "LD-2",
                "company": "None",
                "employees": 1,
                "message": "I am a student and need data for my homework.",
                "status": "new",
            },
        ),
    ),
    "deals.get": (
        "Reads one deal",
        "deal_id",
        _by(
            "deal_id",
            {"deal_id": "DL-1", "customer": "Vayu Energy", "asked_discount": 8, "most_discount": 10, "status": "open"},
            {"deal_id": "DL-2", "customer": "Nila Foods", "asked_discount": 25, "most_discount": 10, "status": "open"},
        ),
    ),
    "contracts.get": (
        "Reads one contract",
        "contract_id",
        _by(
            "contract_id",
            {"contract_id": "CT-1", "partner": "Kaveri Paper", "ends_on": "2027-03-31", "text": CONTRACT},
        ),
    ),
    "posts.get": (
        "Reads one draft post",
        "post_id",
        _by(
            "post_id",
            {
                "post_id": "PT-1",
                "channel": "LinkedIn",
                "text": "Our new chairs are here. Come and try them in Pune.",
                "status": "draft",
            },
            {
                "post_id": "PT-2",
                "channel": "LinkedIn",
                "text": "The number one chair in India. Guaranteed!",
                "status": "draft",
            },
        ),
    ),
}

# Tool: (what it does, optional filters, the answer)
LISTS: dict[str, tuple[str, dict[str, type], dict]] = {
    "payslips.changed": (
        "Lists payslips that changed by more than some percent since last month",
        {"month": str, "above_percent": float},
        {
            "payslips": [
                {"payslip_id": "PS-1", "name": "Ravi Kumar", "change_percent": 42},
                {"payslip_id": "PS-2", "name": "Anu Nair", "change_percent": -35},
            ]
        },
    ),
    "contracts.ending": (
        "Lists contracts that end within some days",
        {"within_days": int},
        {"contracts": [{"contract_id": "CT-1", "partner": "Kaveri Paper", "ends_on": "2027-03-31"}]},
    ),
    "campaigns.over_budget": (
        "Lists running campaigns that cost more than their budget",
        {},
        {
            "campaigns": [
                {"campaign_id": "CP-1", "name": "Festival", "spent": 120000, "budget": 100000},
                {"campaign_id": "CP-2", "name": "Search", "spent": 61000, "budget": 50000},
            ]
        },
    ),
    "stock.low": (
        "Lists items that must be ordered again",
        {},
        {
            "items": [
                {"sku": "BOX-S", "name": "Small box", "in_stock": 40, "reorder_quantity": 500, "price": 3000, "days_left": 4},
                {"sku": "TAPE", "name": "Tape", "in_stock": 12, "reorder_quantity": 200, "price": 800, "days_left": 2},
                {"sku": "LABEL", "name": "Label", "in_stock": 90, "reorder_quantity": 1000, "price": 1500, "days_left": 9},
            ]
        },
    ),
    "shipments.late": (
        "Lists shipments that are late",
        {},
        {"shipments": [{"shipment_id": "SH-7", "customer": "Asha Traders", "days_late": 3}]},
    ),
}

# Tool: (what it does, its fields)
ACTIONS: dict[str, tuple[str, dict[str, type]]] = {
    "accounts.create": ("Creates the account of a new employee", {"employee_id": str}),
    "accounts.close": ("Closes the account of an employee on their last day", {"employee_id": str, "last_day": str}),
    "laptops.assign": ("Sends a laptop to an employee", {"employee_id": str, "location": str}),
    "laptops.collect": ("Collects the laptop of an employee", {"employee_id": str}),
    "payroll.enroll": ("Adds an employee to the payroll", {"employee_id": str}),
    "payroll.stop": ("Stops the pay of an employee after a day", {"employee_id": str, "last_day": str}),
    "messages.send": ("Sends a message to one person", {"to": str, "text": str}),
    "leave_requests.approve": ("Approves one leave request", {"request_id": str, "days": float}),
    "payslips.hold": ("Holds a payslip until a person looks at it", {"payslip_id": str, "reason": str}),
    "salary_advances.pay": ("Pays a salary advance", {"request_id": str, "amount": float, "currency": str}),
    "access.grant": ("Gives access to a system", {"request_id": str, "system": str, "level": str}),
    "purchase_orders.create": (
        "Orders from a supplier",
        {"request_id": str, "supplier": str, "amount": float, "currency": str},
    ),
    "tickets.assign": ("Gives a ticket to a team", {"ticket_id": str, "team": str, "is_urgent": bool}),
    "refunds.create": (
        "Pays money back to a customer",
        {"ticket_id": str, "order_id": str, "amount": float, "currency": str},
    ),
    "leads.assign": ("Gives a lead to a salesperson", {"lead_id": str, "score": float, "note": str}),
    "leads.close": ("Closes a lead", {"lead_id": str, "note": str}),
    "deals.set_discount": ("Sets the discount of a deal, in percent", {"deal_id": str, "percent": float}),
    "contracts.add_note": ("Saves a note on a contract", {"contract_id": str, "note": str}),
    "campaigns.pause": ("Pauses a campaign", {"campaign_id": str, "reason": str}),
    "posts.publish": ("Publishes a post", {"post_id": str}),
    "stock.reorder": ("Orders an item again", {"sku": str, "quantity": int}),
}
