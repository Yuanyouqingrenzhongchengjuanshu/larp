from app.adapters.model_adapter import ModelAdapter
from app.schemas.common import EvidenceRef
from app.schemas.creator_assist import CreatorAssistRequest
from app.tools.creator_tool_registry import CreatorToolRegistry
from app.tools.creator_tool_types import CreatorAssistExecutionResult, CreatorToolContext


class CreatorToolOrchestrator:

    def __init__(self, registry: CreatorToolRegistry | None = None) -> None:
        self.registry = registry or CreatorToolRegistry()

    def assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
        adapter: ModelAdapter,
    ) -> CreatorAssistExecutionResult:
        tools = self.registry.resolve(request.scene)
        if not tools:
            assist = adapter.generate_creator_assist(request, evidence)
            return CreatorAssistExecutionResult(
                suggestions=assist.suggestions,
                risk_notes=assist.risk_notes,
                risk_flag=assist.risk_flag,
                confidence_level=assist.confidence_level,
                operation_mode=assist.operation_mode,
                structured_payload=assist.structured_payload,
            )

        context = CreatorToolContext(
            request=request,
            evidence=evidence,
            adapter=adapter,
        )
        for tool in tools:
            tool.run(context)

        return CreatorAssistExecutionResult(
            suggestions=context.suggestions or context.raw_suggestions,
            risk_notes=context.risk_notes,
            risk_flag=context.risk_flag,
            confidence_level=context.confidence_level,
            operation_mode=context.operation_mode,
            structured_payload=context.structured_payload or (context.raw_assist.structured_payload if context.raw_assist else {}),
        )
