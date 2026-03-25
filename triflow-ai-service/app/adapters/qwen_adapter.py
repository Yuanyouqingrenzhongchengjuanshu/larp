from app.adapters.model_adapter import GeneratedNpcReply, ModelAdapter
from app.schemas.common import EvidenceRef, MemoryCandidate
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


class QwenAdapter(ModelAdapter):
    provider_name = "qwen"

    def generate_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> list[str]:
        first_hint = evidence[0].snippet if evidence else "保持角色身份与时代语气一致。"
        return [
            f"围绕“{request.instruction}”补一段更具画面感的提示，避免现代口语。",
            f"创作时优先遵守：{first_hint}",
        ]

    def generate_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        player_text = str(request.playerAction.get("text") or "此事容我细想。")
        return GeneratedNpcReply(
            reply_text=f"此事我已记下。就你所言“{player_text}”，眼下只可依现有线索谨慎应对。",
            scene_action={"actionType": "HOLD_SCENE", "reason": "WAIT_FOR_MORE_EVIDENCE"},
            memory_candidates=[
                MemoryCandidate(
                    summaryText=f"NPC {request.npcRoleId} 记录了玩家提到的内容：{player_text}",
                    memoryType="ROLE_MEMORY",
                    importance=0.7,
                    tags=["npc", "player_action"],
                )
            ],
            risk_flag="LOW",
            confidence_level="MEDIUM",
        )
