from app.adapters.openai_compatible_adapter import OpenAICompatibleAdapter
from app.core.config import Settings


class LlamaAdapter(OpenAICompatibleAdapter):
    provider_name = "llama"

    def __init__(self, settings: Settings) -> None:
        super().__init__(settings=settings)

    @property
    def model_name(self) -> str:
        return self.settings.llama_model
