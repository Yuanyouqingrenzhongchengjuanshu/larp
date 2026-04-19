from app.schemas.common import EvidenceRef
from app.schemas.npc import NpcRespondRequest
from app.tools.npc_tool_registry import NpcToolRegistry
from app.tools.npc_tool_types import NpcToolContext, NpcToolExecutionResult


class NpcToolOrchestrator:

    def __init__(self, registry: NpcToolRegistry | None = None) -> None:
        self.registry = registry or NpcToolRegistry()

    def prepare(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> NpcToolExecutionResult:
        context = NpcToolContext(
            request=request,
            evidence=evidence,
        )
        for tool in self.registry.resolve():
            tool.run(context)

        return NpcToolExecutionResult(
            request=context.prepared_request or request,
            normalized_action=context.normalized_action,
            reply_policy=context.reply_policy,
        )
