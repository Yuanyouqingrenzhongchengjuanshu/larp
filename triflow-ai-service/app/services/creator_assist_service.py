from uuid import uuid4

from app.adapters.registry import ModelAdapterRegistry
from app.retrieval.retrieval_service import RetrievalService
from app.schemas.common import EvidenceRef
from app.schemas.creator_assist import CreatorAssistRequest, CreatorAssistResponse


class CreatorAssistService:

    def __init__(self, model_registry: ModelAdapterRegistry, retrieval_service: RetrievalService) -> None:
        self.model_registry = model_registry
        self.retrieval_service = retrieval_service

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
        adapter = self.model_registry.resolve()
        suggestions = adapter.generate_creator_assist(request, evidence_refs)
        return CreatorAssistResponse(
            requestId=f"ai_req_{uuid4().hex}",
            suggestions=suggestions,
            riskFlag="LOW",
            confidenceLevel="MEDIUM",
        )
