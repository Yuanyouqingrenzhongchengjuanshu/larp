import unittest

from app.adapters.registry import ModelAdapterRegistry
from app.core.config import Settings
from app.memory.redis_memory_store import RedisMemoryStore
from app.retrieval.in_memory_vector_store import InMemoryVectorStore
from app.retrieval.retrieval_service import RetrievalService
from app.schemas.consistency import ConsistencyCheckRequest
from app.schemas.memory import MemoryUpsertRequest
from app.schemas.npc import NpcRespondRequest
from app.services.consistency_service import ConsistencyService
from app.services.memory_service import MemoryService
from app.services.npc_service import NpcInteractionService


class NpcMemoryMainFlowTest(unittest.TestCase):

    def setUp(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="",
            openai_api_key="",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        self.vector_store = InMemoryVectorStore()
        self.memory_store = RedisMemoryStore()
        self.retrieval_service = RetrievalService(
            vector_store=self.vector_store,
            memory_store=self.memory_store,
            recent_limit=5,
        )
        self.memory_service = MemoryService(
            memory_store=self.memory_store,
            vector_store=self.vector_store,
        )
        self.consistency_service = ConsistencyService()
        self.npc_service = NpcInteractionService(
            model_registry=ModelAdapterRegistry(default_provider="qwen", settings=settings),
            retrieval_service=self.retrieval_service,
            memory_service=self.memory_service,
            consistency_service=self.consistency_service,
        )

    def test_should_retrieve_plot_memory_for_chinese_query(self) -> None:
        self.memory_service.upsert(
            MemoryUpsertRequest(
                sessionId="session_3001",
                memoryType="PLOT_SUMMARY",
                sourceEventId="event_9001",
                summaryText="血迹木牌与更夫口供形成关联。",
                tags=["script:script_1001", "stage:FREE_INTERACTION"],
                importance=0.9,
            )
        )

        evidence_refs = self.retrieval_service.retrieve_for_npc(
            self._build_request("我想继续追问血迹木牌的来历")
        )

        self.assertTrue(
            any(ref.source == "plot_memory" and "血迹木牌" in ref.snippet for ref in evidence_refs)
        )

    def test_should_persist_memory_candidates_for_followup_turn(self) -> None:
        first_response = self.npc_service.respond(self._build_request("我查看夜巡木牌上的血迹"))

        self.assertTrue(first_response.memoryCandidates)
        self.assertTrue(self.memory_store.list_recent("session_3001", limit=5))

        second_response = self.npc_service.respond(self._build_request("刚才那条血迹线索还记得吗"))

        self.assertTrue(
            any(ref.source == "redis_hot_memory" for ref in second_response.evidenceRefs)
        )

    def test_should_accept_string_visible_clues_in_hard_state(self) -> None:
        request = self._build_request("我继续追问账房门角的异常。")
        request.hardState["visibleClues"] = ["夜巡木牌", "更房口供冲突"]

        response = self.npc_service.respond(request)

        self.assertTrue(response.replyText)

    def test_should_assign_investigation_memory_type_for_inspect_action(self) -> None:
        request = self._build_request("我继续核对更房口供冲突。", action_type="INSPECT")

        response = self.npc_service.respond(request)

        self.assertTrue(response.memoryCandidates)
        self.assertEqual("INVESTIGATION_NOTE", response.memoryCandidates[0].memoryType)

    def test_should_answer_other_npc_question_without_template_repetition(self) -> None:
        request = self._build_request(
            "为什么只有你一个人回复？其他人呢？",
            action_type="SPEAK",
            npc_role_name="更夫",
        )

        response = self.npc_service.respond(request)

        self.assertNotIn("你这句话我记下了", response.replyText)
        self.assertNotIn("下一步", response.replyText)
        self.assertFalse(response.replyText.startswith("更夫"))
        self.assertTrue("旁人" in response.replyText or "其他" in response.replyText)
        self.assertEqual("EXPLAIN_NPC_SCOPE", response.sceneAction["actionType"])

    def test_should_vary_open_dialogue_fallback_by_player_text(self) -> None:
        first_response = self.npc_service.respond(
            self._build_request("我说的话有声音吗？", action_type="SPEAK", npc_role_name="更夫")
        )
        second_response = self.npc_service.respond(
            self._build_request("你在教我做事？", action_type="SPEAK", npc_role_name="更夫")
        )

        self.assertNotEqual(first_response.replyText, second_response.replyText)
        self.assertNotIn("下一步", first_response.replyText)
        self.assertNotIn("下一步", second_response.replyText)
        self.assertFalse(first_response.replyText.startswith("更夫"))
        self.assertFalse(second_response.replyText.startswith("更夫"))

    def test_should_treat_string_false_as_no_inline_next_step(self) -> None:
        request = self._build_request("眼下没方向了，下一步该查什么？", action_type="SPEAK")
        request.outputConstraint["includeNextStepInReply"] = "false"

        response = self.npc_service.respond(request)

        self.assertNotIn("下一步：", response.replyText)
        self.assertEqual("GUIDE_PLAYER", response.sceneAction["actionType"])

    def test_should_answer_addressed_bookkeeper_with_role_specific_testimony(self) -> None:
        response = self.npc_service.respond(
            self._build_request("账房老仆 你来说两句", action_type="SPEAK", npc_role_name="账房老仆")
        )

        self.assertNotIn("账房老仆 你来说两句", response.replyText)
        self.assertNotIn("我听见了", response.replyText)
        self.assertNotIn("下一步", response.replyText)
        self.assertFalse(response.replyText.startswith("账房老仆"))
        self.assertTrue("账房" in response.replyText or "值夜册" in response.replyText)
        self.assertEqual("ANSWER_ROLE_PROMPT", response.sceneAction["actionType"])

    def test_should_answer_addressed_lantern_maid_with_role_specific_testimony(self) -> None:
        response = self.npc_service.respond(
            self._build_request("掌灯侍女,你还有什么要说的?", action_type="SPEAK", npc_role_name="掌灯侍女")
        )

        self.assertNotIn("掌灯侍女,你还有什么要说的", response.replyText)
        self.assertNotIn("我只能照眼下能见的说", response.replyText)
        self.assertNotIn("下一步", response.replyText)
        self.assertFalse(response.replyText.startswith("掌灯侍女"))
        self.assertTrue("灯" in response.replyText or "账房外" in response.replyText)
        self.assertEqual("ANSWER_ROLE_PROMPT", response.sceneAction["actionType"])

    def test_should_answer_addressed_profile_npc_without_echoing_player_text(self) -> None:
        request = self._build_request(
            "香案童子 你来说两句",
            action_type="SPEAK",
            npc_role_name="香案童子",
        )
        request.hardState["targetNpcProfile"] = {
            "roleName": "香案童子",
            "publicSetting": "守着祠堂香案，昨夜添灯时看见供桌边有新落的烛灰。",
            "speakingStyle": "怯生生，只说自己亲眼见过的细节。",
            "goals": ["说明香案旁的烛灰异常"],
            "taboos": ["不要替任何人定罪"],
        }

        response = self.npc_service.respond(request)

        self.assertNotIn("香案童子 你来说两句", response.replyText)
        self.assertNotIn("我听见了", response.replyText)
        self.assertFalse(response.replyText.startswith("香案童子"))
        self.assertTrue("香案" in response.replyText or "烛灰" in response.replyText)
        self.assertEqual("ANSWER_ROLE_PROMPT", response.sceneAction["actionType"])

    def test_should_not_echo_addressed_question_when_waiting_for_more_evidence(self) -> None:
        response = self.npc_service.respond(
            self._build_request("账房老仆，你知道谁动过钥匙吗？", action_type="SPEAK", npc_role_name="账房老仆")
        )

        self.assertNotIn("你问“账房老仆，你知道谁动过钥匙吗？”", response.replyText)
        self.assertNotIn("我只能照眼下能见的说", response.replyText)
        self.assertFalse(response.replyText.startswith("账房老仆"))
        self.assertTrue("账房" in response.replyText or "钥匙" in response.replyText)

    def test_should_keep_voice_check_intent_when_player_mentions_npc_name(self) -> None:
        response = self.npc_service.respond(
            self._build_request("更夫，我说的话有声音吗？", action_type="SPEAK", npc_role_name="更夫")
        )

        self.assertIn("听得见", response.replyText)
        self.assertNotEqual("ANSWER_ROLE_PROMPT", response.sceneAction["actionType"])
        self.assertNotIn("夜巡，不是断案", response.replyText)

    def test_should_keep_pushback_intent_when_player_mentions_npc_name(self) -> None:
        response = self.npc_service.respond(
            self._build_request("更夫，你在教我做事？", action_type="SPEAK", npc_role_name="更夫")
        )

        self.assertIn("不敢教你做事", response.replyText)
        self.assertNotEqual("ANSWER_ROLE_PROMPT", response.sceneAction["actionType"])
        self.assertNotIn("夜巡，不是断案", response.replyText)

    def test_should_block_reply_that_leaks_hidden_clue(self) -> None:
        response = self.consistency_service.check(
            ConsistencyCheckRequest(
                sessionId="session_3001",
                candidateReply="密诏就藏在书房暗格，你此刻便可取走。",
                hardState={
                    "sessionStatus": "IN_PROGRESS",
                    "currentStageId": "FREE_INTERACTION",
                    "hiddenClueNames": ["密诏"],
                },
                visibleClues=[{"clueId": "clue_1", "name": "玉佩"}],
                branchState={"currentBranchId": "branch_1"},
                checkMode="PRE_RETURN",
            )
        )

        self.assertFalse(response.passed)
        self.assertEqual("STATE_CONFLICT", response.riskFlag)
        self.assertIsNotNone(response.suggestedFallbackReply)

    def _build_request(
        self,
        text: str,
        action_type: str = "DIALOGUE",
        npc_role_name: str | None = None,
    ) -> NpcRespondRequest:
        output_constraint = {"provider": "qwen", "tone": "国风克制"}
        if npc_role_name:
            output_constraint["npcRoleName"] = npc_role_name

        return NpcRespondRequest(
            sessionId="session_3001",
            roomId="room_4001",
            scriptId="script_1001",
            scriptVersionId="version_2001",
            npcRoleId="npc_5001",
            playerAction={
                "actionType": action_type,
                "text": text,
            },
            hardState={
                "sessionStatus": "IN_PROGRESS",
                "currentStageId": "FREE_INTERACTION",
                "visibleClues": [{"clueId": "clue_1", "name": "夜巡木牌"}],
            },
            recentContext=[],
            retrievalPolicy={"mode": "CLUE_QUERY"},
            outputConstraint=output_constraint,
        )


if __name__ == "__main__":
    unittest.main()
