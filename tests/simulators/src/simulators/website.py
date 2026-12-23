"""The website of a carrier. The browser agent looks up shipments here, as a person would."""

from fastapi import APIRouter
from fastapi.responses import HTMLResponse

router = APIRouter(include_in_schema=False)
PLACES = {
    "SH-7": "SH-7 is in Nagpur. It arrives on 2027-01-04.",
    "SH-8": "SH-8 was delivered on 2026-12-21.",
}
FORM = """<!doctype html><html lang="en"><title>Sahyadri Carrier</title><h1>Where is my parcel?</h1>
<form><label>Shipment number <input name="number"></label> <button>Track</button></form><p>%s</p></html>"""


@router.get("/tracking", response_class=HTMLResponse)
def tracking(number: str = "") -> str:
    """The number itself is never shown, so nobody can put a script into the page."""
    return FORM % (PLACES.get(number, "We do not know this number.") if number else "")
