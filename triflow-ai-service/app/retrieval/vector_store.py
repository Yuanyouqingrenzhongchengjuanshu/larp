from abc import ABC, abstractmethod
from typing import Any

from app.retrieval.models import RetrievedEvidence


class VectorStore(ABC):

    @abstractmethod
    def upsert(self, collection_name: str, text: str, metadata: dict[str, Any]) -> str:
        raise NotImplementedError

    @abstractmethod
    def search(
        self,
        collection_name: str,
        query: str,
        limit: int = 3,
        filters: dict[str, Any] | None = None,
    ) -> list[RetrievedEvidence]:
        raise NotImplementedError
