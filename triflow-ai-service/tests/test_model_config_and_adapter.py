import os
import unittest

from app.adapters.registry import ModelAdapterRegistry
from app.adapters.qwen_adapter import QwenAdapter
from app.core.config import Settings
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


class ModelConfigAndAdapterTest(unittest.TestCase):

    def test_settings_should_read_openai_compatible_fields(self) -> None:
        old_env = os.environ.copy()
        try:
            os.environ["TRIFLOW_DEFAULT_MODEL_PROVIDER"] = "llama"
            os.environ["TRIFLOW_OPENAI_BASE_URL"] = "https://example.com/v1"
            os.environ["TRIFLOW_OPENAI_API_KEY"] = "test-key"
            os.environ["TRIFLOW_QWEN_MODEL"] = "qwen-plus"
            os.environ["TRIFLOW_LLAMA_MODEL"] = "llama-3.1-8b-instruct"
            os.environ["TRIFLOW_OPENAI_TIMEOUT_SECONDS"] = "45"
            os.environ["TRIFLOW_OPENAI_TEMPERATURE"] = "0.35"

            settings = Settings.from_env()

            self.assertEqual("llama", settings.default_model_provider)
            self.assertEqual("https://example.com/v1", settings.openai_base_url)
            self.assertEqual("test-key", settings.openai_api_key)
            self.assertEqual("qwen-plus", settings.qwen_model)
            self.assertEqual("llama-3.1-8b-instruct", settings.llama_model)
            self.assertEqual(45.0, settings.openai_timeout_seconds)
            self.assertEqual(0.35, settings.openai_temperature)
        finally:
            os.environ.clear()
            os.environ.update(old_env)

    def test_adapter_should_keep_fallback_when_openai_config_missing(self) -> None:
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
        adapter = QwenAdapter(settings=settings)

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                worldType="架空古风",
                sourceText="夜宴与旧案交织",
                instruction="请生成三幕式剧情草稿",
                constraints=[],
            ),
            evidence=[],
        )
        npc_reply = adapter.generate_npc_reply(
            NpcRespondRequest(
                sessionId="session_1",
                roomId="room_1",
                scriptId="script_1",
                scriptVersionId="version_1",
                npcRoleId="npc_1",
                playerAction={"actionType": "DIALOGUE", "text": "掌柜可曾见过玉佩主人"},
                hardState={"sessionStatus": "IN_PROGRESS", "currentStageId": "FREE_INTERACTION"},
                recentContext=[],
                retrievalPolicy={},
                outputConstraint={},
            ),
            evidence=[],
        )

        self.assertTrue(assist.suggestions)
        self.assertTrue(npc_reply.reply_text)

    def test_registry_should_use_request_scoped_model_config(self) -> None:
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
        registry = ModelAdapterRegistry(default_provider="qwen", settings=settings)

        adapter = registry.resolve(
            model_config={
                "provider": "custom-openai",
                "baseUrl": "https://example.test/v1",
                "apiKey": "user-secret-key",
                "modelName": "moonshot-v1-8k",
                "temperature": 0.4,
                "timeoutSeconds": 45,
            },
        )

        self.assertEqual("custom-openai", adapter.provider_name)
        self.assertEqual("moonshot-v1-8k", adapter.model_name)
        self.assertEqual("https://example.test/v1", adapter.settings.openai_base_url)
        self.assertEqual("user-secret-key", adapter.settings.openai_api_key)
        self.assertEqual(45.0, adapter.settings.openai_timeout_seconds)
        self.assertEqual(0.4, adapter.settings.openai_temperature)
        self.assertTrue(adapter._is_configured())

    def test_adapter_should_fallback_when_openai_chat_raises_exception(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        adapter._chat = lambda *args, **kwargs: (_ for _ in ()).throw(PermissionError("ssl init failed"))

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                worldType="架空古风",
                sourceText="夜宴与旧案交织",
                instruction="请生成三幕式剧情草稿",
                constraints=[],
            ),
            evidence=[],
        )
        npc_reply = adapter.generate_npc_reply(
            NpcRespondRequest(
                sessionId="session_1",
                roomId="room_1",
                scriptId="script_1",
                scriptVersionId="version_1",
                npcRoleId="npc_1",
                playerAction={"actionType": "DIALOGUE", "text": "掌柜可曾见过玉佩主人"},
                hardState={"sessionStatus": "IN_PROGRESS", "currentStageId": "FREE_INTERACTION"},
                recentContext=[],
                retrievalPolicy={},
                outputConstraint={},
            ),
            evidence=[],
        )

        self.assertTrue(assist.suggestions)
        self.assertTrue(npc_reply.reply_text)

    def test_adapter_should_not_retry_schema_request_after_timeout(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        call_count = {"value": 0}

        def timeout_chat(*args, **kwargs):
            call_count["value"] += 1
            raise TimeoutError("request timed out")

        adapter._chat = timeout_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                assistType="REWRITE_SETTING",
                scene="SCRIPT_CREATE",
                worldType="架空古风",
                sourceText="宫廷疑案",
                instruction="请生成一版主档",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual(1, call_count["value"])
        self.assertTrue(assist.suggestions)

    def test_npc_adapter_should_use_tool_fallback_when_model_returns_plain_text(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        adapter._chat = lambda *args, **kwargs: "账房老仆 你来说两句我听见了，但这话要落到夜巡木牌上才算数。"
        fallback_call_count = {"value": 0}
        original_fallback = adapter._fallback_npc_reply

        def counted_fallback(*args, **kwargs):
            fallback_call_count["value"] += 1
            return original_fallback(*args, **kwargs)

        adapter._fallback_npc_reply = counted_fallback

        npc_reply = adapter.generate_npc_reply(
            NpcRespondRequest(
                sessionId="session_1",
                roomId="room_1",
                scriptId="script_1",
                scriptVersionId="version_1",
                npcRoleId="npc_bookkeeper",
                playerAction={"actionType": "SPEAK", "text": "账房老仆 你来说两句"},
                hardState={
                    "sessionStatus": "IN_PROGRESS",
                    "currentStageId": "stage-investigation",
                    "visibleClues": [{"clueId": "clue_1", "title": "夜巡木牌"}],
                },
                recentContext=[],
                retrievalPolicy={"mode": "DIALOGUE"},
                outputConstraint={
                    "npcRoleName": "账房老仆",
                    "toolkit": {
                        "replyPolicy": {
                            "fallbackReplyText": "“我管账房锁钥，不敢乱攀人。昨夜门封像被人重贴过，值夜册那一行墨色也偏新。”",
                            "fallbackSceneAction": {
                                "actionType": "ANSWER_ROLE_PROMPT",
                                "reason": "PLAYER_ADDRESSED_NPC",
                                "focusClue": "夜巡木牌",
                            },
                        },
                    },
                },
            ),
            evidence=[],
        )

        self.assertNotIn("账房老仆 你来说两句", npc_reply.reply_text)
        self.assertIn("值夜册", npc_reply.reply_text)
        self.assertEqual("ANSWER_ROLE_PROMPT", npc_reply.scene_action["actionType"])
        self.assertEqual(1, fallback_call_count["value"])

    def test_adapter_should_parse_plot_scene_json_schema_into_labeled_suggestions(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        captured_response_format = {}

        def fake_chat(*args, **kwargs):
            captured_response_format["value"] = kwargs.get("response_format")
            return """
        {
          "operationMode": "append",
          "nodes": [
            {"summary": "夜宴开席，众人互试虚实。", "nodeType": "OPENING"},
            {"summary": "账册残页现身，旧案调查被重新拉开。", "nodeType": "INVESTIGATION"}
          ],
          "branches": [
            {"triggerRule": "完成账册比对后进入第二幕调查。"}
          ],
          "riskNotes": ["建议后续补充祠堂礼制冲突。"]
        }
        """
        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="PLOT_EDITOR",
                contextPayload={"operationMode": "append"},
                worldType="架空古风",
                sourceText="夜宴与旧案交织",
                instruction="请补一组剧情候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual(
            [
                "节点建议：夜宴开席，众人互试虚实。",
                "节点类型：OPENING",
                "节点建议：账册残页现身，旧案调查被重新拉开。",
                "节点类型：INVESTIGATION",
                "分支建议：完成账册比对后进入第二幕调查。",
            ],
            assist.suggestions,
        )
        self.assertEqual(["建议后续补充祠堂礼制冲突。"], assist.risk_notes)
        self.assertEqual("append", assist.operation_mode)
        self.assertIsInstance(captured_response_format["value"], dict)
        self.assertEqual("json_schema", captured_response_format["value"]["type"])

    def test_adapter_should_parse_script_create_scene_json_schema_into_structured_payload(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        captured_response_format = {}

        def fake_chat(*args, **kwargs):
            captured_response_format["value"] = kwargs.get("response_format")
            return """
        {
          "title": "长夜宫谋",
          "theme": "宫廷权谋",
          "worldType": "架空古风",
          "summary": "围绕礼制、权欲与旧案展开多方试探。",
          "playerCountMin": 4,
          "playerCountMax": 6,
          "expectedDurationMinutes": 150,
          "riskNotes": ["建议补充玩家身份差异化。"]
        }
        """
        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="draft-script",
                scriptVersionId="draft-script-create",
                assistType="REWRITE_SETTING",
                scene="SCRIPT_CREATE",
                contextPayload={},
                worldType="架空古风",
                sourceText="宫廷夜宴与旧案纠葛",
                instruction="请生成主档候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual("长夜宫谋", assist.structured_payload["title"])
        self.assertEqual(4, assist.structured_payload["playerCountMin"])
        self.assertEqual(["建议补充玩家身份差异化。"], assist.risk_notes)
        self.assertIn("标题建议：长夜宫谋", assist.suggestions)
        self.assertIsInstance(captured_response_format["value"], dict)
        self.assertEqual("json_schema", captured_response_format["value"]["type"])

    def test_adapter_should_keep_string_risk_notes_as_single_note(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)

        def fake_chat(*args, **kwargs):
            return """
        {
          "title": "宫阙权谋录",
          "theme": "宫廷权谋",
          "worldType": "架空古风",
          "summary": "围绕皇权更迭与世家博弈展开。",
          "playerCountMin": null,
          "playerCountMax": null,
          "expectedDurationMinutes": null,
          "riskNotes": "权谋题材需注意剧情尺度与伦理边界。"
        }
        """
        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                assistType="REWRITE_SETTING",
                scene="SCRIPT_CREATE",
                contextPayload={},
                worldType="架空古风",
                sourceText="宫廷疑案",
                instruction="请生成主档候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertIn("权谋题材需注意剧情尺度与伦理边界。", assist.risk_notes)
        self.assertNotIn("权", assist.risk_notes)

    def test_adapter_should_parse_role_editor_scene_json_schema_into_structured_payload(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        captured_response_format = {}

        def fake_chat(*args, **kwargs):
            captured_response_format["value"] = kwargs.get("response_format")
            return """
        {
          "roleName": "裴相",
          "roleType": "AI_NPC",
          "publicSetting": "表面主持礼制清议，实则借旧案操盘朝局。",
          "privateSetting": "暗中持有能颠覆先帝遗诏的秘卷。",
          "speakingStyle": "古雅含锋",
          "goals": ["借祭典清洗异己", "逼出旧案知情人"],
          "taboos": ["不可提前暴露秘卷", "不可公开与外戚同盟"],
          "riskNotes": ["建议补充与核心案件的直接关系。"]
        }
        """
        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="ROLE_EDITOR",
                contextPayload={},
                worldType="架空古风",
                sourceText="表面忠诚，实际有私心的权臣",
                instruction="请生成角色候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual("裴相", assist.structured_payload["roleName"])
        self.assertEqual("AI_NPC", assist.structured_payload["roleType"])
        self.assertEqual(["借祭典清洗异己", "逼出旧案知情人"], assist.structured_payload["goals"])
        self.assertIn("角色名称：裴相", assist.suggestions)
        self.assertEqual(["建议补充与核心案件的直接关系。"], assist.risk_notes)
        self.assertIsInstance(captured_response_format["value"], dict)
        self.assertEqual("json_schema", captured_response_format["value"]["type"])

    def test_adapter_should_keep_string_role_goal_and_taboo_fields_as_lines(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)

        def fake_chat(*args, **kwargs):
            return """
        {
          "roleName": "沈砚之",
          "roleType": "PLAYER",
          "publicSetting": "沈家远房侄孙，文弱书生。",
          "privateSetting": "真实身份与旧案有关。",
          "speakingStyle": "克制沉稳",
          "goals": "1. 暗中调查父亲当年真相。\\n2. 保护母亲与妹妹。",
          "taboos": "不可提前公开真实身份。",
          "riskNotes": []
        }
        """

        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="ROLE_EDITOR",
                contextPayload={},
                worldType="架空古风",
                sourceText="沈家远房侄孙，文弱书生。",
                instruction="请生成角色候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual(
            ["1. 暗中调查父亲当年真相。", "2. 保护母亲与妹妹。"],
            assist.structured_payload["goals"],
        )
        self.assertEqual(["不可提前公开真实身份。"], assist.structured_payload["taboos"])
        self.assertNotIn("暗", assist.structured_payload["goals"])

    def test_adapter_should_parse_clue_editor_scene_json_schema_into_structured_payload(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        captured_response_format = {}

        def fake_chat(*args, **kwargs):
            captured_response_format["value"] = kwargs.get("response_format")
            return """
        {
          "title": "染血腰牌",
          "revealStageId": "node-2",
          "visibilityRule": "第二幕公开搜查后可见",
          "verifyRule": "与账册残页对照后确认归属",
          "riskNotes": ["建议补充线索与持有人身份的因果关系。"]
        }
        """

        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="CLUE_EDITOR",
                contextPayload={},
                worldType="架空古风",
                sourceText="夜宴中流出的旧案关键物证",
                instruction="请生成一条线索候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual("染血腰牌", assist.structured_payload["title"])
        self.assertEqual("node-2", assist.structured_payload["revealStageId"])
        self.assertEqual("与账册残页对照后确认归属", assist.structured_payload["verifyRule"])
        self.assertIn("线索标题：染血腰牌", assist.suggestions)
        self.assertEqual(["建议补充线索与持有人身份的因果关系。"], assist.risk_notes)
        self.assertIsInstance(captured_response_format["value"], dict)
        self.assertEqual("json_schema", captured_response_format["value"]["type"])

    def test_adapter_should_retry_plot_generation_without_schema_when_provider_rejects_response_format(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        attempts: list[object] = []

        def fake_chat(*args, **kwargs):
            attempts.append(kwargs.get("response_format"))
            if kwargs.get("response_format") is not None:
                raise ValueError("response_format not supported")
            return """
            {
              "operationMode": "append",
              "nodes": [
                {"summary": "夜宴后账册残页流出，旧案调查重启。", "nodeType": "INVESTIGATION"}
              ],
              "branches": [],
              "riskNotes": []
            }
            """

        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="PLOT_EDITOR",
                contextPayload={"operationMode": "append"},
                worldType="架空古风",
                instruction="请补一组剧情候选",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual(2, len(attempts))
        self.assertIsInstance(attempts[0], dict)
        self.assertIsNone(attempts[1])
        self.assertEqual(
            ["节点建议：夜宴后账册残页流出，旧案调查重启。", "节点类型：INVESTIGATION"],
            assist.suggestions,
        )

    def test_adapter_should_include_insert_after_branch_target_in_plot_prompt(self) -> None:
        settings = Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="https://example.com/v1",
            openai_api_key="test-key",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
        )
        adapter = QwenAdapter(settings=settings)
        captured_prompts: list[str] = []

        def fake_chat(prompt, **kwargs):
            captured_prompts.append(prompt)
            return """
            {
              "operationMode": "insert_after",
              "nodes": [
                {"summary": "侍从临阵改口，夜宴僵局被打破。", "nodeType": "TWIST"}
              ],
              "branches": [],
              "riskNotes": []
            }
            """

        adapter._chat = fake_chat

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="PLOT_EDITOR",
                contextPayload={
                    "operationMode": "insert_after",
                    "targetNodeId": "node-1",
                    "insertAfterToNodeId": "node-2",
                },
                worldType="架空古风",
                sourceText="夜宴已起，旧案线索尚未完全显露。",
                instruction="在夜宴节点后插入一段侍从改口的转折。",
                constraints=[],
            ),
            evidence=[],
        )

        self.assertEqual("insert_after", assist.operation_mode)
        self.assertIn("insertAfterToNodeId: node-2", captured_prompts[0])

    def test_plot_fallback_should_not_echo_internal_control_lines_into_node_suggestion(self) -> None:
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
        adapter = QwenAdapter(settings=settings)

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="PLOT_EDITOR",
                contextPayload={
                    "operationMode": "insert_after",
                    "targetNodeId": "node-1",
                    "insertAfterToNodeId": "node-2",
                },
                worldType="架空古风",
                sourceText="夜宴已起，旧案线索尚未完全显露。",
                instruction="\n".join([
                    "在夜宴主线和旧案调查之间插入一个侍从改口的转折，只顺延选中的后继分支。",
                    "scene: PLOT_EDITOR",
                    "operationMode: insert_after",
                    "targetNodeId: node-1",
                    "insertAfterToNodeId: node-2",
                    "只输出剧情候选，不要输出角色卡或线索包。",
                    "建议字段只使用：节点建议、节点类型、分支建议。",
                ]),
                constraints=[],
            ),
            evidence=[],
        )

        self.assertTrue(assist.suggestions)
        self.assertIn("侍从改口", assist.suggestions[0])
        self.assertNotIn("scene:", assist.suggestions[0])
        self.assertNotIn("operationMode:", assist.suggestions[0])
        self.assertNotIn("targetNodeId:", assist.suggestions[0])
        self.assertNotIn("insertAfterToNodeId:", assist.suggestions[0])

    def test_plot_fallback_should_prefer_user_freeform_intent_over_frontend_boilerplate(self) -> None:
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
        adapter = QwenAdapter(settings=settings)

        assist = adapter.generate_creator_assist(
            CreatorAssistRequest(
                scriptId="script_1",
                scriptVersionId="version_1",
                assistType="REWRITE_SETTING",
                scene="PLOT_EDITOR",
                contextPayload={"operationMode": "insert_after"},
                worldType="架空古风",
                sourceText="夜宴已起，旧案线索尚未完全显露。",
                instruction="\n".join([
                    "请围绕剧情编排生成候选，不要输出角色卡或线索包。",
                    "请尽量按字段返回：节点建议、节点类型、分支建议。",
                    "本次采纳方式：insert_after",
                    "在夜宴主线和旧案调查之间插入一个侍从改口的转折。",
                ]),
                constraints=[],
            ),
            evidence=[],
        )

        self.assertTrue(assist.suggestions)
        self.assertIn("侍从改口", assist.suggestions[0])
        self.assertNotIn("请围绕剧情编排生成候选", assist.suggestions[0])
        self.assertNotIn("本次采纳方式", assist.suggestions[0])


if __name__ == "__main__":
    unittest.main()
