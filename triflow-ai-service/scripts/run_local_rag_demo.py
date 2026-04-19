import json
from pathlib import Path
import sys
from typing import Any

AI_SERVICE_ROOT = Path(__file__).resolve().parents[1]
if str(AI_SERVICE_ROOT) not in sys.path:
    sys.path.insert(0, str(AI_SERVICE_ROOT))

from app.core.config import Settings
from app.memory.redis_memory_store import RedisMemoryStore
from app.retrieval.retrieval_service import RetrievalService
from app.retrieval.vector_store_factory import create_vector_store
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.memory import MemoryUpsertRequest
from app.schemas.npc import NpcRespondRequest
from app.services.memory_service import MemoryService


REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT = REPO_ROOT / "output" / "local-rag-demo-result.json"


def run_demo(output_path: Path | None = None) -> dict[str, Any]:
    settings = Settings.from_env()
    vector_store = create_vector_store(settings)
    memory_store = RedisMemoryStore()
    retrieval_service = RetrievalService(
        vector_store=vector_store,
        memory_store=memory_store,
        recent_limit=settings.memory_recent_limit,
    )
    memory_service = MemoryService(memory_store=memory_store, vector_store=vector_store)

    seed_knowledge_id = vector_store.upsert(
        collection_name="guofeng_knowledge",
        text="春灯会闭市后，旧当铺、灯牌、账册与婚契残页可组成架空古风悬疑场景。",
        metadata={
            "worldType": "架空古风",
            "topic": "灯影旧契",
            "source": "local-demo",
        },
    )

    creator_evidence = retrieval_service.retrieve_for_creator(
        CreatorAssistRequest(
            scriptId="demo-three-lamp",
            scriptVersionId="demo-three-lamp-v1",
            assistType="PLAYABILITY_EVALUATION",
            scene="PLAYABILITY_EVALUATION",
            worldType="架空古风",
            instruction="评估春灯会旧当铺、灯牌、账册和旧契残页是否构成国风悬疑闭环。",
            constraints=["本地演示只检索证据，不调用外部模型"],
        )
    )

    memory_response = memory_service.upsert(
        MemoryUpsertRequest(
            sessionId="session_local_rag",
            memoryType="PLOT_SUMMARY",
            sourceEventId="event_local_001",
            summaryText="旧契残页、三更口供与账册第七页撕痕形成闭环，指向陆青瓷藏契灭证。",
            tags=["script:demo-three-lamp", "stage:confrontation", "clue:old-contract"],
            importance=0.92,
        )
    )

    npc_evidence = retrieval_service.retrieve_for_npc(
        NpcRespondRequest(
            sessionId="session_local_rag",
            roomId="room_local_rag",
            scriptId="demo-three-lamp",
            scriptVersionId="demo-three-lamp-v1",
            npcRoleId="npc-watchman-aqi",
            playerAction={
                "actionType": "SPEAK",
                "text": "我继续追问旧契残页、三更口供和账册第七页撕痕之间的关系。",
            },
            hardState={
                "sessionStatus": "PLAYING",
                "currentStageId": "stage-confrontation",
                "visibleClues": [
                    {"clueId": "clue-old-contract-fragment", "title": "旧契残页"},
                    {"clueId": "clue-third-watch-testimony", "title": "三更口供"},
                    {"clueId": "clue-ledger-page-seven", "title": "账册第七页撕痕"},
                ],
            },
            retrievalPolicy={"mode": "CLUE_QUERY"},
            outputConstraint={"npcRoleName": "更夫阿戚"},
        )
    )

    creator_sources = sorted({item.source for item in creator_evidence})
    npc_sources = sorted({item.source for item in npc_evidence})
    checks = {
        "creatorKnowledgeRetrieved": "guofeng_knowledge" in creator_sources,
        "plotMemoryRetrieved": "plot_memory" in npc_sources,
        "hotMemoryRetrieved": "redis_hot_memory" in npc_sources,
    }
    result = {
        "status": "PASS" if all(checks.values()) else "FAIL",
        "vectorStoreProvider": settings.vector_store_provider,
        "seedKnowledgeId": seed_knowledge_id,
        "memoryId": memory_response.memoryId,
        "checks": checks,
        "creatorEvidenceSources": creator_sources,
        "creatorEvidence": [_evidence_to_dict(item) for item in creator_evidence],
        "npcEvidenceSources": npc_sources,
        "npcEvidence": [_evidence_to_dict(item) for item in npc_evidence],
    }

    target = output_path or DEFAULT_OUTPUT
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(
        json.dumps(result, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    return result


def _evidence_to_dict(evidence: Any) -> dict[str, Any]:
    if hasattr(evidence, "model_dump"):
        return evidence.model_dump()
    if hasattr(evidence, "__dict__"):
        return dict(evidence.__dict__)
    return dict(evidence)


if __name__ == "__main__":
    demo_result = run_demo()
    print(json.dumps(demo_result, ensure_ascii=False, indent=2))
