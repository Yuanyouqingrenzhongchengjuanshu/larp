from abc import ABC, abstractmethod
from dataclasses import dataclass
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


class ModelAdapter(ABC):

    provider_name: str

    @abstractmethod
    def generate_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> list[str]:
        raise NotImplementedError

    @abstractmethod
    def generate_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        raise NotImplementedError
