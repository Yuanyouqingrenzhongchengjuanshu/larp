import os
from dataclasses import dataclass
from functools import lru_cache

from dotenv import load_dotenv

load_dotenv()


@dataclass(frozen=True)
class Settings:
    service_name: str
    api_prefix: str
    internal_service_token: str
    default_model_provider: str
    memory_recent_limit: int
    openai_base_url: str
    openai_api_key: str
    qwen_model: str
    llama_model: str
    openai_timeout_seconds: float
    openai_temperature: float
    vector_store_provider: str = "memory"
    milvus_uri: str = ""
    milvus_token: str = ""
    milvus_db_name: str = "default"
    milvus_embedding_model: str = "all-MiniLM-L6-v2"
    milvus_text_max_length: int = 8192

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
            openai_base_url=os.getenv("TRIFLOW_OPENAI_BASE_URL", "").strip(),
            openai_api_key=os.getenv("TRIFLOW_OPENAI_API_KEY", "").strip(),
            qwen_model=os.getenv("TRIFLOW_QWEN_MODEL", "qwen-turbo"),
            llama_model=os.getenv("TRIFLOW_LLAMA_MODEL", "llama-3.1-8b-instruct"),
            openai_timeout_seconds=float(os.getenv("TRIFLOW_OPENAI_TIMEOUT_SECONDS", "30")),
            openai_temperature=float(os.getenv("TRIFLOW_OPENAI_TEMPERATURE", "0.2")),
            vector_store_provider=os.getenv("TRIFLOW_VECTOR_STORE_PROVIDER", "memory").strip(),
            milvus_uri=os.getenv("TRIFLOW_MILVUS_URI", "").strip(),
            milvus_token=os.getenv("TRIFLOW_MILVUS_TOKEN", "").strip(),
            milvus_db_name=os.getenv("TRIFLOW_MILVUS_DB_NAME", "default").strip(),
            milvus_embedding_model=os.getenv(
                "TRIFLOW_MILVUS_EMBEDDING_MODEL",
                "all-MiniLM-L6-v2",
            ).strip(),
            milvus_text_max_length=int(os.getenv("TRIFLOW_MILVUS_TEXT_MAX_LENGTH", "8192")),
        )


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings.from_env()
