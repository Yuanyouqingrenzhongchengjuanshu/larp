from app.memory.store import MemoryStore
from app.retrieval.models import RetrievedEvidence
from app.retrieval.vector_store import VectorStore
from app.schemas.common import EvidenceRef
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


class RetrievalService:

    def __init__(self, vector_store: VectorStore, memory_store: MemoryStore, recent_limit: int) -> None:
        self.vector_store = vector_store
        self.memory_store = memory_store
        self.recent_limit = recent_limit

    def retrieve_for_creator(self, request: CreatorAssistRequest) -> list[RetrievedEvidence]:
        evidence = self.vector_store.search(
            collection_name="guofeng_knowledge",
            query=f"{request.worldType} {request.instruction}",
            limit=3,
        )
        if evidence:
            return evidence
        return [
            RetrievedEvidence(
                reference_id=f"world_{request.worldType.lower()}",
                source="guofeng_knowledge",
                snippet=f"世界观 {request.worldType} 的表达应保持国风语义与角色身份一致。",
                score=0.72,
                metadata={"worldType": request.worldType},
            )
        ]

    def retrieve_for_npc(self, request: NpcRespondRequest) -> list[EvidenceRef]:
        query_text = str(request.playerAction.get("text") or request.playerAction.get("actionType") or "")
        script_hits = self.vector_store.search(
            collection_name="script_memory",
            query=query_text,
            limit=2,
            filters={"scriptId": request.scriptId},
        )
        plot_hits = self.vector_store.search(
            collection_name="plot_memory",
            query=query_text,
            limit=2,
            filters={"sessionId": request.sessionId},
        )
        recent_memories = self.memory_store.list_recent(request.sessionId, limit=self.recent_limit)
        evidence_refs = [
            EvidenceRef(
                referenceId=hit.reference_id,
                source=hit.source,
                snippet=hit.snippet,
                score=hit.score,
                metadata=hit.metadata,
            )
            for hit in [*script_hits, *plot_hits]
        ]
        for memory in recent_memories[:2]:
            evidence_refs.append(
                EvidenceRef(
                    referenceId=memory.memory_id,
                    source="redis_hot_memory",
                    snippet=memory.summary_text,
                    score=0.68,
                    metadata={"memoryType": memory.memory_type, "tags": memory.tags},
                )
            )
        if evidence_refs:
            return evidence_refs
        return [
            EvidenceRef(
                referenceId=f"npc_role_{request.npcRoleId}",
                source="role_card",
                snippet="优先依据角色卡、当前硬状态与已公开线索进行保守回答。",
                score=0.75,
                metadata={"npcRoleId": request.npcRoleId},
            )
        ]
