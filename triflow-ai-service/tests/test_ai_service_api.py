import unittest

from fastapi.testclient import TestClient

from app.main import create_app


class AiServiceApiContractTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls) -> None:
        cls.client = TestClient(create_app())
        cls.headers = {"X-Internal-Service-Token": "dev-internal-token"}

    def test_requires_internal_service_token(self) -> None:
        response = self.client.post(
            "/internal/ai/creator-assist",
            json={
                "scriptId": "script_1001",
                "scriptVersionId": "version_2001",
                "assistType": "PLOT_POLISH",
                "worldType": "ANCIENT_CHINA",
                "instruction": "补足开场对白",
            },
        )

        self.assertEqual(response.status_code, 401)

    def test_creator_assist_returns_contract_shape(self) -> None:
        response = self.client.post(
            "/internal/ai/creator-assist",
            headers=self.headers,
            json={
                "scriptId": "script_1001",
                "scriptVersionId": "version_2001",
                "assistType": "PLOT_POLISH",
                "worldType": "ANCIENT_CHINA",
                "sourceText": "第一幕开场对白偏平。",
                "instruction": "补足更有代入感的开场提示",
                "constraints": ["保留国风语气", "不引入现代词汇"],
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertIn("requestId", data)
        self.assertIn("suggestions", data)
        self.assertIn("riskFlag", data)
        self.assertIn("confidenceLevel", data)
        self.assertIsInstance(data["suggestions"], list)

    def test_npc_response_returns_structured_fields(self) -> None:
        response = self.client.post(
            "/internal/ai/npc/respond",
            headers=self.headers,
            json={
                "sessionId": "session_3001",
                "roomId": "room_4001",
                "scriptId": "script_1001",
                "scriptVersionId": "version_2001",
                "npcRoleId": "npc_5001",
                "playerAction": {
                    "actionType": "DIALOGUE",
                    "text": "掌柜可曾见过玉佩的主人？",
                },
                "hardState": {
                    "sessionStatus": "IN_PROGRESS",
                    "currentStageId": "FREE_INTERACTION",
                },
                "recentContext": [
                    {"speaker": "PLAYER", "text": "我在后院见到奇怪脚印。"},
                ],
                "retrievalPolicy": {"mode": "FACT_QUERY"},
                "outputConstraint": {"tone": "国风克制"},
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertIn("requestId", data)
        self.assertIn("replyText", data)
        self.assertIn("sceneAction", data)
        self.assertIn("memoryCandidates", data)
        self.assertIn("riskFlag", data)
        self.assertIn("confidenceLevel", data)
        self.assertIn("evidenceRefs", data)

    def test_memory_upsert_returns_memory_identifier(self) -> None:
        response = self.client.post(
            "/internal/ai/memory/upsert",
            headers=self.headers,
            json={
                "sessionId": "session_3001",
                "memoryType": "PLOT_SUMMARY",
                "sourceEventId": "event_9001",
                "summaryText": "玩家确认了玉佩属于失踪书生。",
                "tags": ["线索", "玉佩"],
                "importance": 0.9,
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertTrue(data["stored"])
        self.assertEqual(data["memoryType"], "PLOT_SUMMARY")
        self.assertIn("memoryId", data)

    def test_consistency_check_can_block_closed_session_reply(self) -> None:
        response = self.client.post(
            "/internal/ai/consistency/check",
            headers=self.headers,
            json={
                "sessionId": "session_3001",
                "candidateReply": "且再追查，今夜还能继续搜证。",
                "hardState": {
                    "sessionStatus": "ENDED",
                    "currentStageId": "SETTLEMENT",
                },
                "visibleClues": [{"clueId": "clue_1", "name": "玉佩"}],
                "branchState": {"currentBranchId": "branch_1"},
                "checkMode": "PRE_RETURN",
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertFalse(data["passed"])
        self.assertIn("suggestedFallbackReply", data)


if __name__ == "__main__":
    unittest.main()
