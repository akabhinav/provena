"""The website of a carrier. The browser agent looks up shipments here, as a person would."""

from fastapi import APIRouter, HTTPException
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


HELP = {
    "": ("Help of Sahyadri Carrier", '<a href="/help/pickup">Pickup</a> <a href="/help/damage">Damage</a>'),
    "pickup": ("Pickup", "<p>A driver collects parcels between nine and noon. Book the day before.</p>"),
    "damage": ("Damage", "<p>Report a broken parcel within three days, with a photo.</p>"),
}


@router.get("/help", response_class=HTMLResponse)
@router.get("/help/{name}", response_class=HTMLResponse)
def help_page(name: str = "") -> str:
    """A small website that Provena can read as a whole."""
    if name not in HELP:
        raise HTTPException(404)
    title, body = HELP[name]
    return f"<!doctype html><title>{title}</title><h1>{title}</h1>{body}"
