"""Every test starts with a company that works and with outside systems in a good mood."""

import random

import pytest
import setup_company
from people import BUSINESS_SIMULATOR, FINANCE_SIMULATOR, MODEL_SIMULATOR, STUDIO, http, person


@pytest.fixture(scope="session", autouse=True)
def company() -> None:
    setup_company.main()


@pytest.fixture(autouse=True)
def good_mood():
    calm()
    yield
    calm()


def calm() -> None:
    for address in (BUSINESS_SIMULATOR, FINANCE_SIMULATOR, MODEL_SIMULATOR):
        http.post(f"{address}/control", json={}).raise_for_status()


@pytest.fixture(scope="session")
def dev():
    """Admin, manager and builder of the first company."""
    return person("dev")


@pytest.fixture(scope="session")
def asha():
    """Only a builder of the first company."""
    return person("asha")


@pytest.fixture(scope="session")
def meera():
    """A manager of the first company."""
    return person("meera")


@pytest.fixture(scope="session")
def lena():
    """Admin of another company."""
    return person("lena")


@pytest.fixture(scope="session")
def agents(dev) -> dict[str, str]:
    return {agent["shortName"]: agent["agentId"] for agent in dev.get(f"{STUDIO}/v1/agents")}


@pytest.fixture
def invoice() -> str:
    """An open invoice that matches its order and costs less than 25,000 INR."""
    return f"INV-{random.randint(1100, 1999)}"
