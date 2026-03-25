from typing import Any

from pydantic import BaseModel, Field

from app.schemas.common import EvidenceRef, MemoryCandidate


class NpcRespondRequest(BaseModel):
    sessionId: str
    roomId: str
    scriptId: str
    scriptVersionId: str
    npcRoleId: str
    playerAction: dict[str, Any]
    hardState: dict[str, Any]
    recentContext: list[dict[str, Any]] = Field(default_factory=list)
    retrievalPolicy: dict[str, Any] = Field(default_factory=dict)
    outputConstraint: dict[str, Any] = Field(default_factory=dict)


class NpcRespondResponse(BaseModel):
    requestId: str
    replyText: str
    sceneAction: dict[str, Any]
    memoryCandidates: list[MemoryCandidate]
    riskFlag: str
    confidenceLevel: str
    evidenceRefs: list[EvidenceRef]
