import unittest

from app.adapters.model_adapter import GeneratedCreatorAssist
from app.schemas.creator_assist import CreatorAssistRequest
from app.services.creator_tool_orchestrator import CreatorToolOrchestrator


class _FakeAdapter:

    def __init__(
        self,
        suggestions: list[str],
        risk_notes: list[str] | None = None,
        operation_mode: str | None = None,
    ) -> None:
        self.suggestions = suggestions
        self.risk_notes = risk_notes or []
        self.operation_mode = operation_mode
        self.captured_request = None

    def generate_creator_assist(self, request, evidence):
        self.captured_request = request
        return GeneratedCreatorAssist(
            suggestions=list(self.suggestions),
            risk_notes=list(self.risk_notes),
            operation_mode=self.operation_mode,
        )


class _ExplodingAdapter:

    def generate_creator_assist(self, request, evidence):
        raise AssertionError("playability evaluation should be handled by deterministic project tools")


class CreatorToolOrchestratorTest(unittest.TestCase):

    def test_should_route_plot_scene_through_internal_tool_chain(self) -> None:
        adapter = _FakeAdapter([
            "夜宴对坐，众人各怀心思。",
            "账册残页现身，内廷旧案被重新提起。",
            "分支建议：完成账册比对后进入第二幕调查。",
        ], risk_notes=["建议保留夜宴到旧案的礼制冲突。"], operation_mode="append")
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            sourceText="一场夜宴中，众人被迫在礼法与私欲之间抉择。",
            instruction="我想补一个从夜宴到旧案调查的过渡。",
            constraints=["保持国风礼制", "不要覆盖已有剧情"],
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "append",
                "nodes": [
                    {
                        "nodeId": "node-1",
                        "nodeType": "OPENING",
                        "stageOrder": 1,
                        "summary": "夜宴开席，众人试探彼此立场。",
                    },
                ],
                "branches": [],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual("PLOT_EDITOR", adapter.captured_request.scene)
        self.assertIn("当前剧情节点", adapter.captured_request.sourceText)
        self.assertIn("operationMode: append", adapter.captured_request.instruction)
        self.assertEqual(
            [
                "节点建议：夜宴对坐，众人各怀心思。",
                "节点建议：账册残页现身，内廷旧案被重新提起。",
                "分支建议：完成账册比对后进入第二幕调查。",
            ],
            result.suggestions,
        )
        self.assertIn("当前按 append 模式生成，不会直接覆盖既有剧情。", result.risk_notes)
        self.assertIn("建议保留夜宴到旧案的礼制冲突。", result.risk_notes)
        self.assertEqual("LOW", result.risk_flag)
        self.assertEqual("MEDIUM", result.confidence_level)
        self.assertEqual("append", result.operation_mode)

    def test_should_keep_unlabeled_three_act_candidates_as_nodes_instead_of_forcing_last_item_to_branch(self) -> None:
        adapter = _FakeAdapter([
            "第一幕：夜宴设局，众人互试虚实。",
            "第二幕：账册残页现身，旧案被重新提起。",
            "第三幕：祠堂对质，矛盾全面爆发。",
        ])
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="请补一个完整的三幕推进。",
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "append",
                "nodes": [],
                "branches": [],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual(
            [
                "节点建议：第一幕：夜宴设局，众人互试虚实。",
                "节点建议：第二幕：账册残页现身，旧案被重新提起。",
                "节点建议：第三幕：祠堂对质，矛盾全面爆发。",
            ],
            result.suggestions,
        )

    def test_should_not_truncate_valid_plot_candidates_to_first_four_items(self) -> None:
        adapter = _FakeAdapter([
            "节点建议：夜宴起势，众人各怀心思。",
            "节点类型：OPENING",
            "节点建议：账册残页现身，调查逐步深入。",
            "节点类型：INVESTIGATION",
            "节点建议：祠堂对质，真相逼近。",
            "节点类型：CONFRONTATION",
            "分支建议：完成第三幕后进入结局收束。",
        ])
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="请给我一组完整的三幕候选。",
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "append",
                "nodes": [],
                "branches": [],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual(7, len(result.suggestions))
        self.assertEqual("分支建议：完成第三幕后进入结局收束。", result.suggestions[-1])

    def test_should_ignore_unlabeled_plot_explanations_instead_of_turning_them_into_nodes(self) -> None:
        adapter = _FakeAdapter([
            "节点建议：夜宴开席，众人互探虚实。",
            "节点类型：OPENING",
            "建议后续补充祠堂礼制冲突。",
            "分支建议：完成夜宴试探后进入旧案调查。",
        ])
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="请补一组剧情候选。",
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "append",
                "nodes": [],
                "branches": [],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual(
            [
                "节点建议：夜宴开席，众人互探虚实。",
                "节点类型：OPENING",
                "分支建议：完成夜宴试探后进入旧案调查。",
            ],
            result.suggestions,
        )
        self.assertIn("模型结果中存在未标注的说明文本，已忽略未结构化内容。", result.risk_notes)

    def test_should_forward_insert_after_branch_target_and_warn_selected_downstream_branch(self) -> None:
        adapter = _FakeAdapter([
            "节点建议：侍从临阵改口，夜宴僵局被打破。",
            "节点类型：TWIST",
        ], operation_mode="insert_after")
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="在夜宴节点后插入一个让侍从改口的过渡。",
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "insert_after",
                "targetNodeId": "node-1",
                "insertAfterToNodeId": "node-2",
                "nodes": [],
                "branches": [],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertIn("insertAfterToNodeId: node-2", adapter.captured_request.instruction)
        self.assertIn("当前为 insert_after 模式，将只顺延目标后继节点 node-2。", result.risk_notes)
        self.assertEqual("insert_after", result.operation_mode)

    def test_should_replace_placeholder_and_branch_echo_with_intent_based_minimum_plot_candidate(self) -> None:
        adapter = _FakeAdapter([
            "节点建议：待补摘要",
            "节点类型：ENDING",
            "节点建议：完成第 1 幕后进入下一节点",
            "节点类型：INVESTIGATION",
        ], operation_mode="insert_after")
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="\n".join([
                "请围绕剧情编排生成候选，不要输出角色卡或线索包。",
                "请尽量按字段返回：节点建议、节点类型、分支建议。",
                "本次采纳方式：insert_after",
                "在夜宴主线和旧案调查之间插入一个侍从改口的转折。",
            ]),
            scene="PLOT_EDITOR",
            contextPayload={
                "operationMode": "insert_after",
                "targetNodeId": "node-1",
                "insertAfterToNodeId": "node-2",
                "nodes": [
                    {
                        "nodeId": "node-1",
                        "nodeType": "OPENING",
                        "stageOrder": 1,
                        "summary": "",
                    },
                    {
                        "nodeId": "node-2",
                        "nodeType": "INVESTIGATION",
                        "stageOrder": 2,
                        "summary": "",
                    },
                ],
                "branches": [
                    {
                        "branchId": "branch-1",
                        "fromNodeId": "node-1",
                        "toNodeId": "node-2",
                        "triggerRule": "完成第 1 幕后进入下一节点",
                    },
                ],
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual(
            [
                "节点建议：围绕“在夜宴主线和旧案调查之间插入一个侍从改口的转折。”补足一个承上启下的剧情节点。",
            ],
            result.suggestions,
        )
        self.assertIn("模型结果复用了占位文本或现有分支，已回退为最小剧情候选。", result.risk_notes)

    def test_should_fallback_to_direct_generation_for_non_plot_scene(self) -> None:
        adapter = _FakeAdapter(["围绕主档方向补全世界观说明。"])
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            instruction="请补主档摘要",
            constraints=[],
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual(["围绕主档方向补全世界观说明。"], result.suggestions)
        self.assertEqual([], result.risk_notes)
        self.assertEqual("LOW", result.risk_flag)
        self.assertEqual("MEDIUM", result.confidence_level)
        self.assertIsNone(result.operation_mode)

    def test_should_route_role_editor_scene_through_internal_tool_chain(self) -> None:
        adapter = _FakeAdapter(
            ["角色名称：裴相"],
            risk_notes=["建议补充与核心案件的直接关系。"],
        )
        adapter.generate_creator_assist = lambda request, evidence: (
            setattr(adapter, "captured_request", request) or GeneratedCreatorAssist(
                suggestions=["角色名称：裴相"],
                risk_notes=["建议补充与核心案件的直接关系。"],
                structured_payload={
                    "roleName": "裴相",
                    "roleType": "AI_NPC",
                    "publicSetting": "表面主持礼制清议，实则借旧案操盘朝局。",
                    "privateSetting": "暗中持有能颠覆先帝遗诏的秘卷。",
                    "speakingStyle": "古雅含锋",
                    "goals": ["借祭典清洗异己"],
                    "taboos": ["不可提前暴露秘卷"],
                },
            )
        )
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            sourceText="表面忠诚，实际有私心的权臣",
            instruction="请生成一个权臣角色候选",
            constraints=["保留国风语气"],
            scene="ROLE_EDITOR",
            contextPayload={
                "currentRole": {
                    "roleType": "AI_NPC",
                    "publicSetting": "",
                    "privateSetting": "",
                },
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual("ROLE_EDITOR", adapter.captured_request.scene)
        self.assertIn("请仅返回单个角色候选", adapter.captured_request.instruction)
        self.assertEqual("裴相", result.structured_payload["roleName"])
        self.assertIn("角色名称：裴相", result.suggestions)

    def test_should_route_clue_editor_scene_through_internal_tool_chain(self) -> None:
        adapter = _FakeAdapter(
            ["线索标题：染血腰牌"],
            risk_notes=["建议补充线索与旧案的因果闭环。"],
        )
        adapter.generate_creator_assist = lambda request, evidence: (
            setattr(adapter, "captured_request", request) or GeneratedCreatorAssist(
                suggestions=["线索标题：染血腰牌"],
                risk_notes=["建议补充线索与旧案的因果闭环。"],
                structured_payload={
                    "title": "染血腰牌",
                    "revealStageId": "node-2",
                    "visibilityRule": "第二幕公开搜查后可见",
                    "verifyRule": "与账册残页对照后确认归属。",
                },
            )
        )
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="REWRITE_SETTING",
            worldType="架空古风",
            sourceText="夜宴中流出的旧案关键物证",
            instruction="请生成一条把旧案和夜宴联系起来的线索。",
            constraints=["保留国风语气"],
            scene="CLUE_EDITOR",
            contextPayload={
                "currentClue": {
                    "title": "",
                    "revealStageId": "",
                    "visibilityRule": "",
                    "verifyRule": "",
                },
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=adapter)

        self.assertEqual("CLUE_EDITOR", adapter.captured_request.scene)
        self.assertIn("请仅返回单条线索候选", adapter.captured_request.instruction)
        self.assertEqual("染血腰牌", result.structured_payload["title"])
        self.assertIn("线索标题：染血腰牌", result.suggestions)

    def test_should_evaluate_playability_without_calling_model_adapter(self) -> None:
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="PLAYABILITY_EVALUATION",
            worldType="架空古风",
            instruction="请在提交前评估这个三人剧本是否可玩。",
            scene="PLAYABILITY_EVALUATION",
            contextPayload={
                "script": {
                    "title": "灯影旧契",
                    "summary": "三名故人围绕旧契失踪案互相试探。",
                    "playerCountMin": 3,
                    "playerCountMax": 3,
                    "expectedDurationMinutes": 90,
                },
                "workspace": {
                    "roleDefinitions": [
                        {"roleName": "沈砚", "roleType": "PLAYER", "goals": ["查清旧契去向"], "taboos": ["不能暴露私访"]},
                        {"roleName": "陆青瓷", "roleType": "PLAYER", "goals": ["保护家族名声"], "taboos": ["不能承认藏过契书"]},
                        {"roleName": "韩知微", "roleType": "PLAYER", "goals": ["逼出真正灭证者"], "taboos": ["不能先亮底牌"]},
                        {"roleName": "掌柜", "roleType": "AI_NPC", "goals": ["提供账册口供"]},
                        {"roleName": "更夫", "roleType": "AI_NPC", "goals": ["补足时间线"]},
                    ],
                    "plotNodes": [
                        {"nodeId": "node-1", "nodeType": "OPENING", "summary": "三人入局，旧契失踪。"},
                        {"nodeId": "node-2", "nodeType": "INVESTIGATION", "summary": "核对账册与更点。"},
                        {"nodeId": "node-3", "nodeType": "CONFRONTATION", "summary": "祠堂对质。"},
                        {"nodeId": "node-4", "nodeType": "ENDING", "summary": "根据指认结算。"},
                    ],
                    "plotBranches": [
                        {"branchId": "branch-1", "fromNodeId": "node-1", "toNodeId": "node-2", "triggerRule": "公开旧契残页"},
                        {"branchId": "branch-2", "fromNodeId": "node-2", "toNodeId": "node-3", "triggerRule": "两条线索互证"},
                        {"branchId": "branch-3", "fromNodeId": "node-3", "toNodeId": "node-4", "triggerRule": "完成终局指认"},
                    ],
                    "clueDefinitions": [
                        {"title": "旧契残页", "revealStageId": "node-1", "visibilityRule": "开场可见", "verifyRule": "与账册互证"},
                        {"title": "涂改账册", "revealStageId": "node-2", "visibilityRule": "调查后可见", "verifyRule": "由掌柜确认"},
                        {"title": "三更口供", "revealStageId": "node-2", "visibilityRule": "追问更夫后可见", "verifyRule": "与巡夜时间互证"},
                    ],
                },
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=_ExplodingAdapter())

        self.assertEqual("evaluate_only", result.operation_mode)
        self.assertGreaterEqual(result.structured_payload["score"], 80)
        self.assertEqual("READY", result.structured_payload["grade"])
        self.assertTrue(result.structured_payload["checks"])
        self.assertIn("可玩性评分", result.suggestions[0])
        self.assertEqual("LOW", result.risk_flag)

    def test_should_report_blocking_playability_gaps_for_incomplete_script(self) -> None:
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="PLAYABILITY_EVALUATION",
            worldType="架空古风",
            instruction="请检查是否能提交。",
            scene="PLAYABILITY_EVALUATION",
            contextPayload={
                "script": {
                    "title": "半成稿",
                    "playerCountMin": 3,
                    "playerCountMax": 3,
                },
                "workspace": {
                    "roleDefinitions": [
                        {"roleName": "沈砚", "roleType": "PLAYER"},
                    ],
                    "plotNodes": [
                        {"nodeId": "node-1", "nodeType": "OPENING", "summary": "开场。"},
                    ],
                    "plotBranches": [],
                    "clueDefinitions": [],
                },
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=_ExplodingAdapter())

        self.assertEqual("BLOCKED", result.structured_payload["grade"])
        self.assertLess(result.structured_payload["score"], 60)
        self.assertIn("缺少", "；".join(result.structured_payload["missingSections"]))
        self.assertEqual("HIGH", result.risk_flag)
        self.assertIn("补齐", "；".join(result.suggestions))

    def test_should_not_mark_playability_ready_when_players_or_npcs_are_missing(self) -> None:
        orchestrator = CreatorToolOrchestrator()
        request = CreatorAssistRequest(
            scriptId="script_1",
            scriptVersionId="version_1",
            assistType="PLAYABILITY_EVALUATION",
            worldType="架空古风",
            instruction="请检查是否能提交。",
            scene="PLAYABILITY_EVALUATION",
            contextPayload={
                "script": {
                    "title": "灯影旧契",
                    "summary": "花灯会闭市后，三名旧友围绕旧契、账册和错判展开追问。",
                    "playerCountMin": 4,
                    "playerCountMax": 4,
                    "estimatedDuration": 90,
                },
                "workspace": {
                    "roleDefinitions": [
                        {"name": "沈砚", "roleType": "PLAYER", "publicProfile": "修灯匠", "privateGoal": "查清旧案"},
                        {"name": "陆青瓷", "roleType": "PLAYER", "publicProfile": "绸庄少东家", "privateGoal": "守住家族秘密"},
                        {"name": "韩知微", "roleType": "PLAYER", "publicProfile": "巡街书吏", "privateGoal": "找到账册缺页"},
                    ],
                    "plotNodes": [
                        {"nodeCode": "node-opening", "stage": "opening", "title": "春灯闭市"},
                        {"nodeCode": "node-investigation", "stage": "investigation", "title": "账册追问"},
                        {"nodeCode": "node-confrontation", "stage": "confrontation", "title": "祠灯对质"},
                        {"nodeCode": "node-ending", "stage": "ending", "title": "契尽收束"},
                    ],
                    "plotBranches": [
                        {"fromNodeCode": "node-investigation", "toNodeCode": "node-confrontation", "condition": "集齐账册线索"},
                        {"fromNodeCode": "node-confrontation", "toNodeCode": "node-ending", "condition": "选择真相结局并完成指认"},
                    ],
                    "clueDefinitions": [
                        {"name": "错置灯牌", "visibility": "PUBLIC", "verifyRule": "向更夫核对"},
                        {"name": "账册第七页撕痕", "visibility": "PUBLIC", "verifyRule": "向掌柜核对"},
                        {"name": "三更口供", "visibility": "PUBLIC", "verifyRule": "向更夫核对"},
                    ],
                },
            },
        )

        result = orchestrator.assist(request, evidence=[], adapter=_ExplodingAdapter())

        self.assertEqual("BLOCKED", result.structured_payload["grade"])
        self.assertNotEqual("READY", result.structured_payload["grade"])
        self.assertIn("缺少玩家角色", "；".join(result.structured_payload["missingSections"]))
        self.assertIn("缺少AI NPC 职责", "；".join(result.structured_payload["missingSections"]))


if __name__ == "__main__":
    unittest.main()
