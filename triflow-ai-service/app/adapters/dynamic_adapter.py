from typing import Any

from app.adapters.openai_compatible_adapter import OpenAICompatibleAdapter
from app.core.config import Settings


class DynamicOpenAICompatibleAdapter(OpenAICompatibleAdapter):

    def __init__(self, settings: Settings, model_config: dict[str, Any]) -> None:
        self.provider_name = str(model_config.get("provider") or "custom-openai").strip()
        self._model_name = str(model_config.get("modelName") or model_config.get("model") or "").strip()
        super().__init__(
            settings=Settings(
                service_name=settings.service_name,
                api_prefix=settings.api_prefix,
                internal_service_token=settings.internal_service_token,
                default_model_provider=self.provider_name,
                memory_recent_limit=settings.memory_recent_limit,
                openai_base_url=str(
                    model_config.get("baseUrl")
                    or model_config.get("endpoint")
                    or settings.openai_base_url
                    or ""
                ).strip(),
                openai_api_key=str(model_config.get("apiKey") or settings.openai_api_key or "").strip(),
                qwen_model=self._model_name or settings.qwen_model,
                llama_model=self._model_name or settings.llama_model,
                openai_timeout_seconds=self._read_float(
                    model_config.get("timeoutSeconds"),
                    settings.openai_timeout_seconds,
                ),
                openai_temperature=self._read_float(
                    model_config.get("temperature"),
                    settings.openai_temperature,
                ),
                vector_store_provider=settings.vector_store_provider,
                milvus_uri=settings.milvus_uri,
                milvus_token=settings.milvus_token,
                milvus_db_name=settings.milvus_db_name,
                milvus_embedding_model=settings.milvus_embedding_model,
                milvus_text_max_length=settings.milvus_text_max_length,
            )
        )

    @property
    def model_name(self) -> str:
        return self._model_name

    def _read_float(self, value: Any, fallback: float) -> float:
        try:
            return float(value)
        except (TypeError, ValueError):
            return fallback
