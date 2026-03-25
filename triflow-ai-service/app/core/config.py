import os
from dataclasses import dataclass
from functools import lru_cache


@dataclass(frozen=True)
class Settings:
    service_name: str
    api_prefix: str
    internal_service_token: str
    default_model_provider: str
    memory_recent_limit: int

    @classmethod
    def from_env(cls) -> "Settings":
        return cls(
            service_name=os.getenv("TRIFLOW_AI_SERVICE_NAME", "Triflow AI Service"),
            api_prefix=os.getenv("TRIFLOW_AI_API_PREFIX", "/internal/ai"),
            internal_service_token=os.getenv(
                "TRIFLOW_INTERNAL_SERVICE_TOKEN",
                "dev-internal-token",
            ),
            default_model_provider=os.getenv(
                "TRIFLOW_DEFAULT_MODEL_PROVIDER",
                "qwen",
            ),
            memory_recent_limit=int(os.getenv("TRIFLOW_MEMORY_RECENT_LIMIT", "5")),
        )


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings.from_env()
