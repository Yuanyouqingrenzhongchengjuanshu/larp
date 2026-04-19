from dataclasses import dataclass, field
from typing import Protocol

from app.adapters.model_adapter import GeneratedCreatorAssist, ModelAdapter
from app.schemas.common import EvidenceRef
from app.schemas.creator_assist import CreatorAssistRequest


@dataclass
class CreatorToolContext:
    request: CreatorAssistRequest
    evidence: list[EvidenceRef]
    adapter: ModelAdapter
    prepared_request: CreatorAssistRequest | None = None
    raw_assist: GeneratedCreatorAssist | None = None
    raw_suggestions: list[str] = field(default_factory=list)
    suggestions: list[str] = field(default_factory=list)
    risk_notes: list[str] = field(default_factory=list)
    risk_flag: str = "LOW"
    confidence_level: str = "MEDIUM"
    operation_mode: str | None = None
    structured_payload: dict[str, object] = field(default_factory=dict)


@dataclass(frozen=True)
class CreatorAssistExecutionResult:
    suggestions: list[str]
    risk_notes: list[str]
    risk_flag: str
    confidence_level: str
    operation_mode: str | None = None
    structured_payload: dict[str, object] = field(default_factory=dict)


class CreatorAssistTool(Protocol):

    def run(self, context: CreatorToolContext) -> None:
        raise NotImplementedError
