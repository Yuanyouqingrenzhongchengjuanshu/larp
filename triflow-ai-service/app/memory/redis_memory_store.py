from collections import defaultdict
from typing import Any
from uuid import uuid4

from app.memory.models import MemoryRecord
from app.memory.store import MemoryStore


class RedisMemoryStore(MemoryStore):
    """Local placeholder for hot-memory behavior."""

    def __init__(self) -> None:
        self._records: dict[str, list[MemoryRecord]] = defaultdict(list)

    def append(
        self,
        session_id: str,
        memory_type: str,
        summary_text: str,
        tags: list[str],
        importance: float,
        metadata: dict[str, Any] | None = None,
    ) -> MemoryRecord:
        record = MemoryRecord(
            memory_id=f"mem_{uuid4().hex}",
            session_id=session_id,
            memory_type=memory_type,
            summary_text=summary_text,
            tags=tags,
            importance=importance,
            metadata=metadata or {},
        )
        self._records[session_id].append(record)
        return record

    def list_recent(self, session_id: str, limit: int = 5) -> list[MemoryRecord]:
        return list(reversed(self._records.get(session_id, [])))[:limit]
