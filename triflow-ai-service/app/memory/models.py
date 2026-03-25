from dataclasses import dataclass, field
from typing import Any


@dataclass(frozen=True)
class MemoryRecord:
    memory_id: str
    session_id: str
    memory_type: str
    summary_text: str
    tags: list[str]
    importance: float
    metadata: dict[str, Any] = field(default_factory=dict)
