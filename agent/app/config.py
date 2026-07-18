from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Runtime configuration; secrets are supplied only through the environment."""

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")
    api_base_url: str = "http://backend:8080"
    firecrawl_api_key: SecretStr | None = None
    redis_url: str = "redis://redis:6379/0"


settings = Settings()
