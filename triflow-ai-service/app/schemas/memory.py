from pydantic import BaseModel, Field


class MemoryUpsertRequest(BaseModel):
    sessionId: str
    memoryType: str
    sourceEventId: str | None = None
    summaryText: str
    tags: list[str] = Field(default_factory=list)
    importance: float = 0.5


class MemoryUpsertResponse(BaseModel):
    memoryId: str
    memoryType: str
    stored: bool
