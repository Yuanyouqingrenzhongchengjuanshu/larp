from app.adapters.model_adapter import GeneratedNpcReply, ModelAdapter
from app.schemas.common import EvidenceRef, MemoryCandidate
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


class LlamaAdapter(ModelAdapter):
    provider_name = "llama"

    def generate_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> list[str]:
        return [
            f"将 {request.assistType} 聚焦在当前版本 {request.scriptVersionId} 的氛围统一上。",
            "先用短句铺陈场景，再补充角色关系与情绪钩子。",
        ]

    def generate_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        player_text = str(request.playerAction.get("text") or "此事待议。")
        return GeneratedNpcReply(
            reply_text=f"这番话我听明白了。你所问“{player_text}”，还需与眼前情势一并核对。",
            scene_action={"actionType": "KEEP_DIALOGUE", "reason": "NEED_CONTEXT"},
            memory_candidates=[
                MemoryCandidate(
                    summaryText=f"NPC {request.npcRoleId} 保留了玩家提问的上下文。",
                    memoryType="PLOT_SUMMARY",
                    importance=0.6,
                    tags=["dialogue"],
                )
            ],
            risk_flag="LOW",
            confidence_level="MEDIUM",
        )
