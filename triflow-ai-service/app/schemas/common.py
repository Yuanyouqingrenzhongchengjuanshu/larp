from typing import Any

from pydantic import BaseModel, Field


class MemoryCandidate(BaseModel):
    summaryText: str
    memoryType: str
    importance: float = 0.5
    tags: list[str] = Field(default_factory=list)


class EvidenceRef(BaseModel):
    referenceId: str
    source: str
    snippet: str
    score: float
    metadata: dict[str, Any] = Field(default_factory=dict)
