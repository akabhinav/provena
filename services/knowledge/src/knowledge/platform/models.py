"""The base of every request and answer."""

from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel


class Contract(BaseModel):
    """Uses camelCase on the wire, as all other services do, and cannot be changed later."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, frozen=True)
