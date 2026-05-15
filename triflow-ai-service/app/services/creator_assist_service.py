from uuid import uuid4

from app.adapters.registry import ModelAdapterRegistry
from app.retrieval.retrieval_service import RetrievalService
from app.schemas.common import EvidenceRef
from app.schemas.creator_assist import CreatorAssistRequest, CreatorAssistResponse
from app.services.creator_tool_orchestrator import CreatorToolOrchestrator


class CreatorAssistService:

    def __init__(
        self,
        model_registry: ModelAdapterRegistry,
        retrieval_service: RetrievalService,
        tool_orchestrator: CreatorToolOrchestrator | None = None,
    ) -> None:
        self.model_registry = model_registry
        self.retrieval_service = retrieval_service
        self.tool_orchestrator = tool_orchestrator or CreatorToolOrchestrator()

    def assist(self, request: CreatorAssistRequest) -> CreatorAssistResponse:
        retrieved = self.retrieval_service.retrieve_for_creator(request)
        evidence_refs = [
            EvidenceRef(
                referenceId=item.reference_id,
                source=item.source,
                snippet=item.snippet,
                score=item.score,
                metadata=item.metadata,
            )
            for item in retrieved
        ]
        adapter = self.model_registry.resolve(
            request.modelConfig.get("provider"),
            request.modelConfig,
        )
        execution = self.tool_orchestrator.assist(request, evidence_refs, adapter)
        return CreatorAssistResponse(
            requestId=f"ai_req_{uuid4().hex}",
            suggestions=execution.suggestions,
            riskNotes=execution.risk_notes,
            operationMode=execution.operation_mode,
            structuredPayload=execution.structured_payload,
            riskFlag=execution.risk_flag,
            confidenceLevel=execution.confidence_level,
        )
