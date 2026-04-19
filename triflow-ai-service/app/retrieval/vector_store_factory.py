from app.core.config import Settings
from app.retrieval.in_memory_vector_store import InMemoryVectorStore
from app.retrieval.milvus_vector_store import MilvusVectorStore
from app.retrieval.vector_store import VectorStore


def create_vector_store(settings: Settings) -> VectorStore:
    provider = settings.vector_store_provider.lower().strip()
    if provider == "memory":
        return InMemoryVectorStore()
    if provider == "milvus":
        return MilvusVectorStore(
            uri=settings.milvus_uri,
            token=settings.milvus_token,
            db_name=settings.milvus_db_name,
            embedding_model=settings.milvus_embedding_model,
            text_max_length=settings.milvus_text_max_length,
        )
    raise ValueError(f"Unsupported vector store provider: {settings.vector_store_provider}")
