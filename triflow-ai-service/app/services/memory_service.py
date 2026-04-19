from app.memory.store import MemoryStore
from app.retrieval.vector_store import VectorStore
from app.schemas.memory import MemoryUpsertRequest, MemoryUpsertResponse


class MemoryService:

    def __init__(self, memory_store: MemoryStore, vector_store: VectorStore) -> None:
        self.memory_store = memory_store
        self.vector_store = vector_store

    def upsert(self, request: MemoryUpsertRequest) -> MemoryUpsertResponse:
        record = self.memory_store.append(
            session_id=request.sessionId,
            memory_type=request.memoryType,
            summary_text=request.summaryText,
            tags=request.tags,
            importance=request.importance,
            metadata={"sourceEventId": request.sourceEventId},
        )
        self.vector_store.upsert(
            collection_name="plot_memory",
            text=request.summaryText,
            metadata={
                "sessionId": request.sessionId,
                "memoryType": request.memoryType,
                "sourceEventId": request.sourceEventId,
                "tags": request.tags,
            },
        )
        return MemoryUpsertResponse(
            memoryId=record.memory_id,
            memoryType=request.memoryType,
            stored=True,
        )
