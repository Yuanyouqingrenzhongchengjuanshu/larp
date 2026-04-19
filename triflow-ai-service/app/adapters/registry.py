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

    def resolve(self, provider: str | None = None) -> ModelAdapter:
        candidate = provider or self.default_provider
        return self._adapters.get(candidate, self._adapters[self.default_provider])
