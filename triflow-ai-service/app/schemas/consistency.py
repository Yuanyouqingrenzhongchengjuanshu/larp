from typing import Any

from pydantic import BaseModel, Field


class ConsistencyCheckRequest(BaseModel):
    sessionId: str
    candidateReply: str
    hardState: dict[str, Any]
    visibleClues: list[dict[str, Any]] = Field(default_factory=list)
    branchState: dict[str, Any] = Field(default_factory=dict)
    checkMode: str = "PRE_RETURN"


class ConsistencyCheckResponse(BaseModel):
    passed: bool
    riskFlag: str
    issues: list[str] = Field(default_factory=list)
    suggestedFallbackReply: str | None = None
