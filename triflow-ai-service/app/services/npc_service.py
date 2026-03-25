from uuid import uuid4

from app.adapters.registry import ModelAdapterRegistry
from app.retrieval.retrieval_service import RetrievalService
from app.schemas.consistency import ConsistencyCheckRequest
from app.schemas.npc import NpcRespondRequest, NpcRespondResponse
from app.services.consistency_service import ConsistencyService
from app.services.memory_service import MemoryService


class NpcInteractionService:

    def __init__(
        self,
        model_registry: ModelAdapterRegistry,
        retrieval_service: RetrievalService,
        memory_service: MemoryService,
        consistency_service: ConsistencyService,
    ) -> None:
        self.model_registry = model_registry
        self.retrieval_service = retrieval_service
        self.memory_service = memory_service
        self.consistency_service = consistency_service

    def respond(self, request: NpcRespondRequest) -> NpcRespondResponse:
        evidence_refs = self.retrieval_service.retrieve_for_npc(request)
        provider = request.outputConstraint.get("provider")
        adapter = self.model_registry.resolve(provider)
        generated = adapter.generate_npc_reply(request, evidence_refs)
        consistency = self.consistency_service.check(
            ConsistencyCheckRequest(
                sessionId=request.sessionId,
                candidateReply=generated.reply_text,
                hardState=request.hardState,
                visibleClues=request.hardState.get("visibleClues", []),
                branchState=request.hardState.get("branchState", {}),
                checkMode="PRE_RETURN",
            )
        )

        reply_text = generated.reply_text
        risk_flag = generated.risk_flag
        if not consistency.passed and consistency.suggestedFallbackReply:
            reply_text = consistency.suggestedFallbackReply
            risk_flag = consistency.riskFlag

        return NpcRespondResponse(
            requestId=f"ai_req_{uuid4().hex}",
            replyText=reply_text,
            sceneAction=generated.scene_action,
            memoryCandidates=generated.memory_candidates,
            riskFlag=risk_flag,
            confidenceLevel=generated.confidence_level,
            evidenceRefs=evidence_refs,
        )
