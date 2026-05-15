from typing import Any

from app.adapters.dynamic_adapter import DynamicOpenAICompatibleAdapter
from app.adapters.llama_adapter import LlamaAdapter
from app.adapters.model_adapter import ModelAdapter
from app.adapters.qwen_adapter import QwenAdapter
from app.core.config import Settings


class ModelAdapterRegistry:

    def __init__(self, default_provider: str, settings: Settings) -> None:
        self.default_provider = default_provider
        self._adapters: dict[str, ModelAdapter] = {
            "qwen": QwenAdapter(settings=settings),
            "llama": LlamaAdapter(settings=settings),
        }
        self._settings = settings

    def resolve(
        self,
        provider: str | None = None,
        model_config: dict[str, Any] | None = None,
    ) -> ModelAdapter:
        if self._has_runtime_model_config(model_config):
            return DynamicOpenAICompatibleAdapter(
                settings=self._settings,
                model_config=model_config or {},
            )
        candidate = provider or self.default_provider
        return self._adapters.get(candidate, self._adapters[self.default_provider])

    def _has_runtime_model_config(self, model_config: dict[str, Any] | None) -> bool:
        if not model_config:
            return False
        return bool(
            str(model_config.get("baseUrl") or model_config.get("endpoint") or "").strip()
            and str(model_config.get("apiKey") or "").strip()
            and str(model_config.get("modelName") or model_config.get("model") or "").strip()
        )
