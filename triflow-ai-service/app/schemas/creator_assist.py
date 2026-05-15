from typing import Any

from pydantic import BaseModel, Field


class CreatorAssistRequest(BaseModel):
    scriptId: str | None = None
    scriptVersionId: str | None = None
    assistType: str
    scene: str | None = None
    contextPayload: dict[str, Any] = Field(default_factory=dict)
    worldType: str
    sourceText: str | None = None
    instruction: str
    constraints: list[str] = Field(default_factory=list)
    modelConfig: dict[str, Any] = Field(default_factory=dict)


class CreatorAssistResponse(BaseModel):
    requestId: str
    suggestions: list[str]
    riskNotes: list[str] = Field(default_factory=list)
    operationMode: str | None = None
    structuredPayload: dict[str, Any] = Field(default_factory=dict)
    riskFlag: str
    confidenceLevel: str
