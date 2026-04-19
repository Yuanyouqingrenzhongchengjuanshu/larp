from collections import defaultdict
import re
from typing import Any
from uuid import uuid4

from app.retrieval.models import RetrievedEvidence
from app.retrieval.vector_store import VectorStore


class InMemoryVectorStore(VectorStore):
    """Small local vector-store substitute for unit tests and offline demos."""

    def __init__(self) -> None:
        self._collections: dict[str, list[dict[str, Any]]] = defaultdict(list)

    def upsert(self, collection_name: str, text: str, metadata: dict[str, Any]) -> str:
        vector_id = f"vec_{uuid4().hex}"
        self._collections[collection_name].append(
            {
                "id": vector_id,
                "text": text,
                "metadata": metadata,
            }
        )
        return vector_id

    def search(
        self,
        collection_name: str,
        query: str,
        limit: int = 3,
        filters: dict[str, Any] | None = None,
    ) -> list[RetrievedEvidence]:
        matches: list[RetrievedEvidence] = []
        filters = filters or {}
        for item in self._collections.get(collection_name, []):
            metadata = item["metadata"]
            if any(metadata.get(key) != value for key, value in filters.items()):
                continue
            score = self._score(query=query, text=item["text"])
            if score <= 0:
                continue
            matches.append(
                RetrievedEvidence(
                    reference_id=item["id"],
                    source=collection_name,
                    snippet=item["text"],
                    score=score,
                    metadata=metadata,
                )
            )
        matches.sort(key=lambda evidence: evidence.score, reverse=True)
        return matches[:limit]

    @staticmethod
    def _score(query: str, text: str) -> float:
        normalized_query = InMemoryVectorStore._normalize(query)
        normalized_text = InMemoryVectorStore._normalize(text)
        if not normalized_query or not normalized_text:
            return 0.0
        if normalized_query in normalized_text or normalized_text in normalized_query:
            return 1.0

        query_tokens = InMemoryVectorStore._tokenize(normalized_query)
        text_tokens = InMemoryVectorStore._tokenize(normalized_text)
        overlap = len(query_tokens & text_tokens)
        if overlap:
            return overlap / len(query_tokens)

        query_chars = set(normalized_query)
        text_chars = set(normalized_text)
        char_overlap = len(query_chars & text_chars)
        return char_overlap / len(query_chars) if char_overlap else 0.0

    @staticmethod
    def _normalize(value: str) -> str:
        lowered = value.lower()
        return re.sub(r"[\W_]+", "", lowered, flags=re.UNICODE)

    @staticmethod
    def _tokenize(value: str) -> set[str]:
        if " " in value:
            return {token for token in value.split() if token}
        if len(value) <= 2:
            return {value}
        return {value[index:index + 2] for index in range(len(value) - 1)}
