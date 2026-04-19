from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Any

from app.schemas.common import EvidenceRef, MemoryCandidate
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


@dataclass(frozen=True)
class GeneratedNpcReply:
    reply_text: str
    scene_action: dict[str, Any]
    memory_candidates: list[MemoryCandidate]
    risk_flag: str
    confidence_level: str


@dataclass(frozen=True)
class GeneratedCreatorAssist:
    suggestions: list[str]
    risk_notes: list[str] = field(default_factory=list)
    risk_flag: str = "LOW"
    confidence_level: str = "MEDIUM"
    operation_mode: str | None = None
    structured_payload: dict[str, Any] = field(default_factory=dict)


class ModelAdapter(ABC):

    provider_name: str

    @abstractmethod
    def generate_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        raise NotImplementedError

    @abstractmethod
    def generate_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        raise NotImplementedError
