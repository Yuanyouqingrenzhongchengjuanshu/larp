from dataclasses import dataclass, field
from typing import Any, Protocol

from app.schemas.common import EvidenceRef
from app.schemas.npc import NpcRespondRequest


@dataclass
class NpcToolContext:
    request: NpcRespondRequest
    evidence: list[EvidenceRef]
    normalized_action: dict[str, Any] = field(default_factory=dict)
    reply_policy: dict[str, Any] = field(default_factory=dict)
    prepared_request: NpcRespondRequest | None = None


@dataclass(frozen=True)
class NpcToolExecutionResult:
    request: NpcRespondRequest
    normalized_action: dict[str, Any] = field(default_factory=dict)
    reply_policy: dict[str, Any] = field(default_factory=dict)


class NpcAssistTool(Protocol):

    def run(self, context: NpcToolContext) -> None:
        raise NotImplementedError
