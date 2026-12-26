"""Settings from the environment. The names are the same as in the Java services."""

from functools import lru_cache

from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    """All settings. A missing secret stops the service at the start."""

    db_host: str = "localhost"
    db_port: int = 5432
    db_name: str = "provena"
    db_app_user: str = "provena_app"
    db_app_password: str = "provena_app"
    db_owner_user: str = "provena_owner"
    db_owner_password: str = "provena_owner"
    db_pool_size: int = 16
    # Our own key, and "name=key" of every service with a comma in between.
    internal_private_key: str
    internal_public_keys: str
    auth_issuer: str = "http://localhost:8180/realms/provena"
    # A sign-in token must name this. The server also makes tokens for other apps.
    auth_audience: str = "provena"
    auth_jwks_uri: str = "http://localhost:8180/realms/provena/protocol/openid-connect/certs"
    model_gateway_url: str = "http://localhost:8083"
    otlp_traces_url: str = "http://localhost:4318/v1/traces"
    tracing_enabled: bool = False
    # Private hosts that pages may be loaded from. For tests and for a company's own network.
    trusted_hosts: str = ""
    # How many collections load at the same time. With 0, this copy only answers questions.
    load_workers: int = 3
    # Below this likeness a passage does not answer the question.
    lowest_likeness: float = 0.35

    def database_address(self, user: str, password: str) -> str:
        """Builds the address for one of the two database users."""
        return (
            f"host={self.db_host} port={self.db_port} dbname={self.db_name} "
            f"user={user} password={password} options='-c search_path=knowledge,public'"
        )


@lru_cache
def settings() -> Settings:
    """Reads the settings once."""
    return Settings()
