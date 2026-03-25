from pydantic import BaseModel, Field


class CreatorAssistRequest(BaseModel):
    scriptId: str
    scriptVersionId: str
    assistType: str
    worldType: str
    sourceText: str | None = None
    instruction: str
    constraints: list[str] = Field(default_factory=list)


class CreatorAssistResponse(BaseModel):
    requestId: str
    suggestions: list[str]
    riskFlag: str
    confidenceLevel: str
