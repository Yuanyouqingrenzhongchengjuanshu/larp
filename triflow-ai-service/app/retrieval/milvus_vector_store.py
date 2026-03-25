from collections import defaultdict
from typing import Any
from uuid import uuid4

from app.retrieval.models import RetrievedEvidence
from app.retrieval.vector_store import VectorStore


class MilvusVectorStore(VectorStore):
    """Placeholder vector store that keeps a tiny in-memory index for local verification."""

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
        query_tokens = {token for token in query.lower().split() if token}
        text_tokens = {token for token in text.lower().split() if token}
        if not query_tokens or not text_tokens:
            return 0.0
        overlap = len(query_tokens & text_tokens)
        return overlap / len(query_tokens)
