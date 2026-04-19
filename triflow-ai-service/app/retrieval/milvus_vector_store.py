import json
from typing import Any, Protocol
from uuid import uuid4

from app.retrieval.models import RetrievedEvidence
from app.retrieval.vector_store import VectorStore


class EmbeddingFunction(Protocol):

    def encode_documents(self, texts: list[str]) -> list[Any]:
        ...

    def encode_queries(self, texts: list[str]) -> list[Any]:
        ...


class MilvusVectorStore(VectorStore):
    """Milvus-backed vector store using pymilvus without destructive operations."""

    VECTOR_FIELD = "embedding"
    TEXT_FIELD = "text"
    METADATA_FIELD = "metadata_json"
    ID_FIELD = "id"
    RESERVED_FIELDS = {ID_FIELD, TEXT_FIELD, VECTOR_FIELD, METADATA_FIELD}

    def __init__(
        self,
        uri: str | None = None,
        token: str | None = None,
        db_name: str = "default",
        embedding_model: str = "all-MiniLM-L6-v2",
        text_max_length: int = 8192,
        client: Any | None = None,
        embedding_function: EmbeddingFunction | None = None,
    ) -> None:
        self.client = client or self._create_client(uri=uri, token=token, db_name=db_name)
        self.embedding_function = embedding_function or self._create_embedding_function(embedding_model)
        self.text_max_length = text_max_length
        self._loaded_collections: set[str] = set()

    def upsert(self, collection_name: str, text: str, metadata: dict[str, Any]) -> str:
        vector = self._embed_document(text)
        self._ensure_collection(collection_name=collection_name, dimension=len(vector))
        vector_id = f"vec_{uuid4().hex}"
        dynamic_metadata = {
            key: value for key, value in metadata.items()
            if key not in self.RESERVED_FIELDS
        }
        self.client.upsert(
            collection_name=collection_name,
            data=[
                {
                    self.ID_FIELD: vector_id,
                    self.TEXT_FIELD: self._normalize_text(text),
                    self.VECTOR_FIELD: vector,
                    self.METADATA_FIELD: json.dumps(metadata, ensure_ascii=False),
                    **dynamic_metadata,
                }
            ],
        )
        return vector_id

    def search(
        self,
        collection_name: str,
        query: str,
        limit: int = 3,
        filters: dict[str, Any] | None = None,
    ) -> list[RetrievedEvidence]:
        if not self.client.has_collection(collection_name):
            return []
        self._load_collection(collection_name)
        query_vector = self._embed_query(query)
        response = self.client.search(
            collection_name=collection_name,
            data=[query_vector],
            anns_field=self.VECTOR_FIELD,
            limit=limit,
            output_fields=[self.ID_FIELD, self.TEXT_FIELD, self.METADATA_FIELD],
            filter=self._build_filter(filters or {}),
            search_params={"metric_type": "COSINE", "params": {}},
        )
        return self._to_evidence(collection_name=collection_name, response=response)

    def _ensure_collection(self, collection_name: str, dimension: int) -> None:
        if self.client.has_collection(collection_name):
            self._load_collection(collection_name)
            return

        data_type = self._load_data_type()
        schema = self.client.create_schema(auto_id=False, enable_dynamic_field=True)
        schema.add_field(self.ID_FIELD, data_type.VARCHAR, is_primary=True, max_length=64)
        schema.add_field(self.TEXT_FIELD, data_type.VARCHAR, max_length=self.text_max_length)
        schema.add_field(self.METADATA_FIELD, data_type.VARCHAR, max_length=self.text_max_length)
        schema.add_field(self.VECTOR_FIELD, data_type.FLOAT_VECTOR, dim=dimension)

        index_params = self.client.prepare_index_params()
        index_params.add_index(
            field_name=self.VECTOR_FIELD,
            index_type="AUTOINDEX",
            metric_type="COSINE",
        )
        self.client.create_collection(
            collection_name=collection_name,
            schema=schema,
            index_params=index_params,
        )
        self._load_collection(collection_name)

    def _load_collection(self, collection_name: str) -> None:
        if collection_name in self._loaded_collections:
            return
        self.client.load_collection(collection_name)
        self._loaded_collections.add(collection_name)

    def _embed_document(self, text: str) -> list[float]:
        return self._normalize_vector(self.embedding_function.encode_documents([text])[0])

    def _embed_query(self, query: str) -> list[float]:
        return self._normalize_vector(self.embedding_function.encode_queries([query])[0])

    @staticmethod
    def _normalize_vector(vector: Any) -> list[float]:
        if hasattr(vector, "tolist"):
            vector = vector.tolist()
        return [float(item) for item in vector]

    def _normalize_text(self, text: str) -> str:
        if len(text) <= self.text_max_length:
            return text
        return text[:self.text_max_length]

    @classmethod
    def _build_filter(cls, filters: dict[str, Any]) -> str | None:
        expressions: list[str] = []
        for key, value in filters.items():
            if isinstance(value, bool):
                expressions.append(f"{key} == {str(value).lower()}")
            elif isinstance(value, (int, float)):
                expressions.append(f"{key} == {value}")
            else:
                escaped = str(value).replace("\\", "\\\\").replace('"', '\\"')
                expressions.append(f'{key} == "{escaped}"')
        return " and ".join(expressions) or None

    @classmethod
    def _to_evidence(cls, collection_name: str, response: Any) -> list[RetrievedEvidence]:
        first_page = response[0] if response else []
        evidence: list[RetrievedEvidence] = []
        for hit in first_page:
            entity = cls._hit_entity(hit)
            metadata = cls._metadata_from_entity(entity)
            evidence.append(
                RetrievedEvidence(
                    reference_id=str(entity.get(cls.ID_FIELD) or cls._hit_value(hit, "id")),
                    source=collection_name,
                    snippet=str(entity.get(cls.TEXT_FIELD) or ""),
                    score=float(cls._hit_value(hit, "distance") or cls._hit_value(hit, "score") or 0.0),
                    metadata=metadata,
                )
            )
        return evidence

    @classmethod
    def _hit_entity(cls, hit: Any) -> dict[str, Any]:
        if isinstance(hit, dict):
            entity = hit.get("entity") or hit
            return dict(entity)
        entity = getattr(hit, "entity", None)
        if isinstance(entity, dict):
            return dict(entity)
        if hasattr(hit, "get"):
            maybe_entity = hit.get("entity")
            if isinstance(maybe_entity, dict):
                return dict(maybe_entity)
        return {}

    @staticmethod
    def _hit_value(hit: Any, key: str) -> Any:
        if isinstance(hit, dict):
            return hit.get(key)
        return getattr(hit, key, None)

    @classmethod
    def _metadata_from_entity(cls, entity: dict[str, Any]) -> dict[str, Any]:
        raw_metadata = entity.get(cls.METADATA_FIELD)
        if not raw_metadata:
            return {}
        try:
            metadata = json.loads(str(raw_metadata))
        except json.JSONDecodeError:
            return {}
        return metadata if isinstance(metadata, dict) else {}

    @staticmethod
    def _create_client(uri: str | None, token: str | None, db_name: str) -> Any:
        if not uri:
            raise ValueError("TRIFLOW_MILVUS_URI is required when TRIFLOW_VECTOR_STORE_PROVIDER=milvus")
        from pymilvus import MilvusClient

        kwargs: dict[str, Any] = {"uri": uri, "db_name": db_name}
        if token:
            kwargs["token"] = token
        return MilvusClient(**kwargs)

    @staticmethod
    def _create_embedding_function(embedding_model: str) -> EmbeddingFunction:
        from pymilvus import model

        return model.dense.SentenceTransformerEmbeddingFunction(model_name=embedding_model)

    @staticmethod
    def _load_data_type() -> Any:
        try:
            from pymilvus import DataType
        except ModuleNotFoundError:
            class DataType:
                VARCHAR = "VARCHAR"
                FLOAT_VECTOR = "FLOAT_VECTOR"

        return DataType
