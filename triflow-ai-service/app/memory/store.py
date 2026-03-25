from abc import ABC, abstractmethod
from typing import Any

from app.memory.models import MemoryRecord


class MemoryStore(ABC):

    @abstractmethod
    def append(
        self,
        session_id: str,
        memory_type: str,
        summary_text: str,
        tags: list[str],
        importance: float,
        metadata: dict[str, Any] | None = None,
    ) -> MemoryRecord:
        raise NotImplementedError

    @abstractmethod
    def list_recent(self, session_id: str, limit: int = 5) -> list[MemoryRecord]:
        raise NotImplementedError
