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

    def test_script_create_creator_assist_accepts_unpersisted_draft_without_ids(self) -> None:
        response = self.client.post(
            "/internal/ai/creator-assist",
            headers=self.headers,
            json={
                "assistType": "REWRITE_SETTING",
                "scene": "SCRIPT_CREATE",
                "worldType": "架空古风",
                "sourceText": "宫廷疑案",
                "instruction": "我想把这个剧本改得更偏宫廷权谋。",
                "constraints": ["当前题材：宫廷疑案"],
                "contextPayload": {
                    "currentDraft": {
                        "title": "",
                        "theme": "宫廷疑案",
                        "worldType": "架空古风",
                    },
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertIn("requestId", data)
        self.assertIsInstance(data["suggestions"], list)

    def test_plot_creator_assist_returns_operation_mode_and_risk_notes(self) -> None:
        response = self.client.post(
            "/internal/ai/creator-assist",
            headers=self.headers,
            json={
                "scriptId": "script_1001",
                "scriptVersionId": "version_2001",
                "assistType": "PLOT_POLISH",
                "scene": "PLOT_EDITOR",
                "contextPayload": {
                    "operationMode": "append",
                    "nodes": [],
                    "branches": [],
                },
                "worldType": "ANCIENT_CHINA",
                "instruction": "补一组从夜宴到旧案调查的剧情候选",
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertIn("operationMode", data)
        self.assertIn("riskNotes", data)
        self.assertEqual("append", data["operationMode"])
        self.assertIsInstance(data["riskNotes"], list)

    def test_playability_evaluation_accepts_release_page_payload_shape(self) -> None:
        response = self.client.post(
            "/internal/ai/creator-assist",
            headers=self.headers,
            json={
                "scriptId": "demo-three-lamp",
                "scriptVersionId": "demo-three-lamp-v1",
                "assistType": "PLAYABILITY_EVALUATION",
                "scene": "PLAYABILITY_EVALUATION",
                "worldType": "ANCIENT_CHINA",
                "sourceText": "三人本：灯影旧契。",
                "instruction": "请评估这个三人剧本是否适合提交试玩。",
                "constraints": ["只评估不覆盖内容"],
                "contextPayload": {
                    "script": {
                        "title": "灯影旧契",
                        "summary": "花灯会闭市后，三名旧友围绕旧契、账册和错判展开追问。",
                        "playerCountMin": 3,
                        "playerCountMax": 3,
                        "estimatedDuration": 90,
                    },
                    "workspace": {
                        "roleDefinitions": [
                            {
                                "name": "沈砚",
                                "roleType": "PLAYER",
                                "publicProfile": "修灯匠，负责旧灯楼",
                                "privateGoal": "确认父亲旧案真相",
                            },
                            {
                                "name": "陆青瓷",
                                "roleType": "PLAYER",
                                "publicProfile": "绸庄少东家，熟悉旧契",
                                "privateGoal": "掩盖母亲替人顶罪的细节",
                            },
                            {
                                "name": "韩知微",
                                "roleType": "PLAYER",
                                "publicProfile": "巡街书吏，掌管口供",
                                "privateGoal": "找出账册被撕原因",
                            },
                            {
                                "name": "更夫阿戚",
                                "roleType": "AI_NPC",
                                "publicProfile": "更夫",
                                "privateGoal": "只回答三更前后的响动",
                            },
                        ],
                        "plotNodes": [
                            {
                                "nodeCode": "node-opening",
                                "title": "春灯闭市",
                                "stage": "opening",
                            },
                            {
                                "nodeCode": "node-investigation",
                                "title": "账册追问",
                                "stage": "investigation",
                            },
                            {
                                "nodeCode": "node-confrontation",
                                "title": "祠灯对质",
                                "stage": "confrontation",
                            },
                            {
                                "nodeCode": "node-ending",
                                "title": "契尽收束",
                                "stage": "ending",
                            },
                        ],
                        "plotBranches": [
                            {
                                "fromNodeCode": "node-investigation",
                                "toNodeCode": "node-confrontation",
                                "condition": "找到账册第七页撕痕和三更口供",
                            },
                            {
                                "fromNodeCode": "node-confrontation",
                                "toNodeCode": "node-ending",
                                "condition": "选择真相结局并完成指认",
                            },
                        ],
                        "clueDefinitions": [
                            {
                                "name": "错置灯牌",
                                "visibility": "PUBLIC",
                                "verifyRule": "向更夫阿戚核对三更巡更路线",
                            },
                            {
                                "name": "账册第七页撕痕",
                                "visibility": "PUBLIC",
                                "verifyRule": "向小掌柜周循核对账册缺页",
                            },
                            {
                                "name": "三更口供",
                                "visibility": "PUBLIC",
                                "verifyRule": "更夫阿戚只确认时间不替玩家推理",
                            },
                        ],
                    },
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertEqual("evaluate_only", data["operationMode"])
        self.assertEqual("READY", data["structuredPayload"]["grade"])
        self.assertGreaterEqual(data["structuredPayload"]["score"], 80)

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

    def test_npc_response_should_offer_non_spoiler_hint_for_progress_request(self) -> None:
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
                    "actionType": "SPEAK",
                    "text": "眼下没方向了，下一步该先查什么？",
                },
                "hardState": {
                    "sessionStatus": "PLAYING",
                    "currentStageId": "stage-opening",
                    "currentStageName": "开场导入",
                    "visibleClues": [
                        {"clueId": "clue_1", "title": "夜巡木牌"},
                        {"clueId": "clue_2", "title": "更房口供冲突"},
                    ],
                },
                "recentContext": [
                    {"speaker": "PLAYER", "text": "我们刚到更房，还没理清线索。"},
                ],
                "retrievalPolicy": {"mode": "DIALOGUE"},
                "outputConstraint": {
                    "tone": "国风克制",
                    "npcRoleName": "更夫",
                    "speakingStyle": "谨慎、碎片化作答，只在证据被点中时透露关键信息",
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertIn(data["sceneAction"]["actionType"], ["GUIDE_PLAYER", "ANSWER_INVESTIGATION"])
        self.assertTrue(
            "夜巡木牌" in data["replyText"] or "更房口供冲突" in data["replyText"]
        )
        self.assertNotIn("下一步", data["replyText"])
        self.assertEqual("GUIDE_PLAYER", data["sceneAction"]["actionType"])
        self.assertTrue(
            any(item["memoryType"] == "PROGRESS_HINT" for item in data["memoryCandidates"])
        )

    def test_npc_response_should_react_to_used_clue_with_specific_scene_action(self) -> None:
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
                    "actionType": "USE_CLUE",
                    "text": "我把夜巡木牌递给你，你再看清这是哪一班的牌。",
                },
                "hardState": {
                    "sessionStatus": "PLAYING",
                    "currentStageId": "stage-investigation",
                    "currentStageName": "调查追问",
                    "visibleClues": [
                        {"clueId": "clue_1", "title": "夜巡木牌"},
                        {"clueId": "clue_2", "title": "更房口供冲突"},
                    ],
                },
                "recentContext": [
                    {"speaker": "PLAYER", "text": "我们怀疑木牌被人调换过。"},
                ],
                "retrievalPolicy": {"mode": "CLUE_QUERY"},
                "outputConstraint": {
                    "tone": "国风克制",
                    "npcRoleName": "更夫",
                    "speakingStyle": "谨慎、碎片化作答，只在证据被点中时透露关键信息",
                },
            },
        )

        self.assertEqual(response.status_code, 200)
        data = response.json()
        self.assertEqual("REACT_TO_CLUE", data["sceneAction"]["actionType"])
        self.assertIn("夜巡木牌", data["replyText"])
        self.assertNotIn("下一步", data["replyText"])
        self.assertTrue(
            any(item["memoryType"] == "CLUE_VERIFICATION" for item in data["memoryCandidates"])
        )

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
