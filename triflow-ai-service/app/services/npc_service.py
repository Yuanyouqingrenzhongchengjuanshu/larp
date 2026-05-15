from uuid import uuid4

from app.adapters.registry import ModelAdapterRegistry
from app.retrieval.retrieval_service import RetrievalService
from app.schemas.consistency import ConsistencyCheckRequest
from app.schemas.memory import MemoryUpsertRequest
from app.schemas.npc import NpcRespondRequest, NpcRespondResponse
from app.services.consistency_service import ConsistencyService
from app.services.memory_service import MemoryService
from app.services.npc_tool_orchestrator import NpcToolOrchestrator


class NpcInteractionService:

    def __init__(
        self,
        model_registry: ModelAdapterRegistry,
        retrieval_service: RetrievalService,
        memory_service: MemoryService,
        consistency_service: ConsistencyService,
        tool_orchestrator: NpcToolOrchestrator | None = None,
    ) -> None:
        self.model_registry = model_registry
        self.retrieval_service = retrieval_service
        self.memory_service = memory_service
        self.consistency_service = consistency_service
        self.tool_orchestrator = tool_orchestrator or NpcToolOrchestrator()

    def respond(self, request: NpcRespondRequest) -> NpcRespondResponse:
        evidence_refs = self.retrieval_service.retrieve_for_npc(request)
        prepared = self.tool_orchestrator.prepare(request, evidence_refs)
        prepared_request = prepared.request
        raw_model_config = request.outputConstraint.get("modelConfig")
        model_config = raw_model_config if isinstance(raw_model_config, dict) else {}
        provider = model_config.get("provider") or request.outputConstraint.get("provider")
        adapter = self.model_registry.resolve(provider, model_config)
        generated = adapter.generate_npc_reply(prepared_request, evidence_refs)
        normalized_visible_clues = self._normalize_visible_clues(
            prepared_request.hardState.get("visibleClues", [])
        )
        consistency = self.consistency_service.check(
            ConsistencyCheckRequest(
                sessionId=prepared_request.sessionId,
                candidateReply=generated.reply_text,
                hardState=prepared_request.hardState,
                visibleClues=normalized_visible_clues,
                branchState=prepared_request.hardState.get("branchState", {}),
                checkMode="PRE_RETURN",
            )
        )

        reply_text = generated.reply_text
        risk_flag = generated.risk_flag
        if not consistency.passed and consistency.suggestedFallbackReply:
            reply_text = consistency.suggestedFallbackReply
            risk_flag = consistency.riskFlag
        else:
            self._persist_memory_candidates(prepared_request, generated.memory_candidates)

        return NpcRespondResponse(
            requestId=f"ai_req_{uuid4().hex}",
            replyText=reply_text,
            sceneAction=generated.scene_action,
            memoryCandidates=generated.memory_candidates,
            riskFlag=risk_flag,
            confidenceLevel=generated.confidence_level,
            evidenceRefs=evidence_refs,
        )

    def _normalize_visible_clues(self, raw_visible_clues):
        if not isinstance(raw_visible_clues, list):
            return []

        normalized = []
        for item in raw_visible_clues:
            if isinstance(item, dict):
                normalized.append(item)
                continue
            clue_text = str(item).strip()
            if clue_text:
                normalized.append(
                    {
                        "clueId": clue_text,
                        "name": clue_text,
                        "title": clue_text,
                    }
                )
        return normalized

    def _persist_memory_candidates(
        self,
        request: NpcRespondRequest,
        memory_candidates,
    ) -> None:
        for candidate in memory_candidates:
            tags = list(candidate.tags)
            tags.extend(
                [
                    f"script:{request.scriptId}",
                    f"room:{request.roomId}",
                    f"stage:{request.hardState.get('currentStageId', '')}",
                ]
            )
            self.memory_service.upsert(
                MemoryUpsertRequest(
                    sessionId=request.sessionId,
                    memoryType=candidate.memoryType,
                    sourceEventId=str(
                        request.playerAction.get("clientActionId")
                        or request.playerAction.get("actionType")
                        or "npc_turn"
                    ),
                    summaryText=candidate.summaryText,
                    tags=tags,
                    importance=candidate.importance,
                )
            )
