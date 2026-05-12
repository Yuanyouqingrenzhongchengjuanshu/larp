package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleSaveDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCreateResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReleaseResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptVersionWorkspaceVO;
import com.glowxq.triflow.business.larp.service.impl.LarpCreatorServiceImpl;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.common.core.common.enums.ErrorCodeEnum;
import com.glowxq.common.core.common.exception.common.ClientException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LarpCreatorServiceMainFlowTest {

    @Test
    void shouldCreateScriptGenerateDraftAndPersistPlotContext() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        when(aiService.creatorAssist(any()))
                .thenReturn(buildAiAssistTask(
                        "REWRITE_SETTING",
                        List.of("第一幕：夜宴起势。", "第二幕：旧案翻涌。", "第三幕：祠堂对质。")
                ))
                .thenReturn(buildAiAssistTask(
                        "EXPAND_BRANCH",
                        List.of("支线一：先补草稿。", "支线二：继续补草稿。", "支线三：完成收束。")
                ));
        LarpCreatorServiceImpl service = createLoggedInService(aiService);

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("锦衣夜宴");
        createDTO.setTheme("宫廷疑案");
        createDTO.setWorldType("架空古风");
        createDTO.setSummary("一场夜宴中，众人被迫在礼法与私欲之间抉择。");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(6);
        createDTO.setExpectedDurationMinutes(120);

        ScriptCreateResultVO createResult = service.createScript(createDTO);
        assertNotNull(createResult);
        assertNotNull(createResult.getScriptId());
        assertNotNull(createResult.getInitialVersionId());
        assertEquals("DRAFT", createResult.getStatus());

        ScriptDetailVO detail = service.getScriptDetail(createResult.getScriptId());
        assertEquals("锦衣夜宴", detail.getTitle());
        assertEquals(createResult.getInitialVersionId(), detail.getCurrentEditableVersionId());
        assertFalse(detail.getVersions().isEmpty());

        AiAssistTaskCreateDTO aiDTO = new AiAssistTaskCreateDTO();
        aiDTO.setScriptId(createResult.getScriptId());
        aiDTO.setScriptVersionId(createResult.getInitialVersionId());
        aiDTO.setAssistType("REWRITE_SETTING");
        aiDTO.setWorldType("架空古风");
        aiDTO.setSourceText("夜宴、账册残页、祠堂对质");
        aiDTO.setInstruction("请生成三幕式国风剧情草稿");
        aiDTO.setConstraintProfile(List.of("保持礼制冲突", "避免现代口语"));
        aiDTO.setScene("PLOT_EDITOR");
        aiDTO.setContextPayload(Map.of(
                "operationMode", "append",
                "nodes", List.of(
                        Map.of(
                                "nodeId", "node-opening",
                                "nodeType", "OPENING",
                                "stageOrder", 1,
                                "summary", "夜宴起势"
                        )
                ),
                "branches", List.of()
        ));

        AiAssistTaskVO assistTask = service.createAiAssistTask(aiDTO);
        assertNotNull(assistTask.getTaskId());
        assertEquals("REWRITE_SETTING", assistTask.getAssistType());
        assertFalse(assistTask.getSuggestions().isEmpty());
        ArgumentCaptor<CreatorAiAssistRequestDTO> requestCaptor = ArgumentCaptor.forClass(CreatorAiAssistRequestDTO.class);
        verify(aiService, atLeastOnce()).creatorAssist(requestCaptor.capture());
        CreatorAiAssistRequestDTO forwardedRequest = requestCaptor.getAllValues().getFirst();
        assertEquals("PLOT_EDITOR", forwardedRequest.getScene());
        assertEquals("append", String.valueOf(forwardedRequest.getContextPayload().get("operationMode")));
        assertTrue(forwardedRequest.getContextPayload().containsKey("nodes"));

        PlotGraphSaveDTO plotGraphSaveDTO = new PlotGraphSaveDTO();
        plotGraphSaveDTO.setVersionId(createResult.getInitialVersionId());

        PlotGraphSaveDTO.PlotNodeItem nodeOne = new PlotGraphSaveDTO.PlotNodeItem();
        nodeOne.setNodeId("node-opening");
        nodeOne.setNodeType("OPENING");
        nodeOne.setStageOrder(1);
        nodeOne.setSummary(assistTask.getSuggestions().get(0));

        PlotGraphSaveDTO.PlotNodeItem nodeTwo = new PlotGraphSaveDTO.PlotNodeItem();
        nodeTwo.setNodeId("node-investigation");
        nodeTwo.setNodeType("INVESTIGATION");
        nodeTwo.setStageOrder(2);
        nodeTwo.setSummary(assistTask.getSuggestions().get(1));

        PlotGraphSaveDTO.PlotBranchItem branch = new PlotGraphSaveDTO.PlotBranchItem();
        branch.setBranchId("branch-main");
        branch.setFromNodeId("node-opening");
        branch.setToNodeId("node-investigation");
        branch.setTriggerRule("玩家公开质询侍从");

        plotGraphSaveDTO.setNodes(List.of(nodeOne, nodeTwo));
        plotGraphSaveDTO.setBranches(List.of(branch));

        assertTrue(service.savePlotGraph(createResult.getInitialVersionId(), plotGraphSaveDTO));

        AiAssistTaskCreateDTO followUpAiDTO = new AiAssistTaskCreateDTO();
        followUpAiDTO.setScriptId(createResult.getScriptId());
        followUpAiDTO.setScriptVersionId(createResult.getInitialVersionId());
        followUpAiDTO.setAssistType("EXPAND_BRANCH");
        followUpAiDTO.setWorldType("架空古风");
        followUpAiDTO.setInstruction("基于当前已保存剧情继续扩写");
        followUpAiDTO.setConstraintProfile(List.of("延续悬疑氛围"));

        AiAssistTaskVO followUpAssistTask = service.createAiAssistTask(followUpAiDTO);
        assertFalse(followUpAssistTask.getSuggestions().isEmpty());
        assertTrue(
                followUpAssistTask.getSuggestions().get(0).contains("夜宴")
                        || followUpAssistTask.getSuggestions().get(0).contains("祠堂")
                        || followUpAssistTask.getSuggestions().get(0).contains("账册")
        );
    }

    @Test
    void shouldBuildWorkspaceOverviewFromSavedDraft() {
        LarpCreatorServiceImpl service = createLoggedInService(mock(LarpInternalAiService.class));

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("山雨戏灯");
        createDTO.setTheme("江湖悬案");
        createDTO.setWorldType("架空国风");
        createDTO.setSummary("众人在灯会夜宴中卷入旧案与门规冲突。");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(6);
        createDTO.setExpectedDurationMinutes(90);

        ScriptCreateResultVO createResult = service.createScript(createDTO);

        PlotGraphSaveDTO plotGraphSaveDTO = new PlotGraphSaveDTO();
        plotGraphSaveDTO.setVersionId(createResult.getInitialVersionId());

        PlotGraphSaveDTO.PlotNodeItem nodeOne = new PlotGraphSaveDTO.PlotNodeItem();
        nodeOne.setNodeId("node-1");
        nodeOne.setNodeType("OPENING");
        nodeOne.setStageOrder(1);
        nodeOne.setSummary("第一幕：灯会夜宴上，众人被迫共席。");

        PlotGraphSaveDTO.PlotNodeItem nodeTwo = new PlotGraphSaveDTO.PlotNodeItem();
        nodeTwo.setNodeId("node-2");
        nodeTwo.setNodeType("INVESTIGATION");
        nodeTwo.setStageOrder(2);
        nodeTwo.setSummary("第二幕：旧账残页与失踪信物一同浮出水面。");

        PlotGraphSaveDTO.PlotBranchItem branch = new PlotGraphSaveDTO.PlotBranchItem();
        branch.setBranchId("branch-1");
        branch.setFromNodeId("node-1");
        branch.setToNodeId("node-2");
        branch.setTriggerRule("公开追问掌灯使");

        plotGraphSaveDTO.setNodes(List.of(nodeOne, nodeTwo));
        plotGraphSaveDTO.setBranches(List.of(branch));

        assertTrue(service.savePlotGraph(createResult.getInitialVersionId(), plotGraphSaveDTO));

        ScriptVersionWorkspaceVO workspace = service.getVersionWorkspace(createResult.getInitialVersionId());
        assertNotNull(workspace);
        assertEquals(createResult.getInitialVersionId(), workspace.getVersionId());
        assertEquals(createResult.getScriptId(), workspace.getScriptId());
        assertEquals(0, workspace.getRoleCount());
        assertEquals(2, workspace.getPlotNodeCount());
        assertEquals(1, workspace.getPlotBranchCount());
        assertEquals(0, workspace.getClueCount());
        assertEquals("DRAFT", workspace.getReleaseStatus());
        assertEquals(50, workspace.getCompletionRate());
        assertTrue(workspace.getLastSavedAt() != null && !workspace.getLastSavedAt().isBlank());
        assertEquals(2, workspace.getPlotNodes().size());
        assertEquals("node-1", workspace.getPlotNodes().get(0).getNodeId());
        assertEquals("第一幕：灯会夜宴上，众人被迫共席。", workspace.getPlotNodes().get(0).getSummary());
        assertEquals(1, workspace.getPlotBranches().size());
        assertEquals("branch-1", workspace.getPlotBranches().get(0).getBranchId());
        assertEquals("node-1", workspace.getPlotBranches().get(0).getFromNodeId());
        assertEquals("node-2", workspace.getPlotBranches().get(0).getToNodeId());
    }

    @Test
    void shouldSaveRoleAndClueDraftsWithCreatorContractAndReturnReleaseResult() {
        LarpCreatorServiceImpl service = createLoggedInService(mock(LarpInternalAiService.class));

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("山河夜雨");
        createDTO.setTheme("国风悬疑");
        createDTO.setWorldType("架空古风");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(4);
        createDTO.setExpectedDurationMinutes(120);

        ScriptCreateResultVO createResult = service.createScript(createDTO);

        ScriptRoleSaveDTO playerRole = new ScriptRoleSaveDTO();
        playerRole.setRoleName("沈砚");
        playerRole.setRoleType("PLAYER");
        playerRole.setPublicSetting("礼部侍郎之子，擅长察言观色。");
        playerRole.setPrivateSetting("暗中追查旧案真相。");
        playerRole.setSpeakingStyle("克制沉稳");
        playerRole.setGoals(List.of("查清账册来源"));
        playerRole.setTaboos(List.of("不能暴露家族旧事"));

        ScriptRoleSaveDTO npcRole = new ScriptRoleSaveDTO();
        npcRole.setRoleName("掌灯使");
        npcRole.setRoleType("AI_NPC");
        npcRole.setPublicSetting("负责夜宴灯火调度。");
        npcRole.setPrivateSetting("知晓祠堂密道。");
        npcRole.setSpeakingStyle("古雅含蓄");
        npcRole.setGoals(List.of("维持夜宴秩序"));
        npcRole.setTaboos(List.of("不得主动泄露密道"));

        ScriptRoleBatchSaveDTO roleBatchSaveDTO = new ScriptRoleBatchSaveDTO();
        roleBatchSaveDTO.setVersionId(createResult.getInitialVersionId());
        roleBatchSaveDTO.setRoles(List.of(playerRole, npcRole));

        assertTrue(service.saveRoles(createResult.getInitialVersionId(), roleBatchSaveDTO));

        PlotClueSaveDTO clue = new PlotClueSaveDTO();
        clue.setClueId("clue-1");
        clue.setTitle("染血木牌");
        clue.setRevealStageId("node-1");
        clue.setVisibilityRule("第一幕搜证后可见");
        clue.setVerifyRule("与账册残页对照后生效");

        PlotClueBatchSaveDTO clueBatchSaveDTO = new PlotClueBatchSaveDTO();
        clueBatchSaveDTO.setVersionId(createResult.getInitialVersionId());
        clueBatchSaveDTO.setClues(List.of(clue));

        assertTrue(service.saveClues(createResult.getInitialVersionId(), clueBatchSaveDTO));

        ScriptVersionWorkspaceVO workspace = service.getVersionWorkspace(createResult.getInitialVersionId());
        assertEquals(2, workspace.getRoleCount());
        assertEquals(1, workspace.getClueCount());
        assertEquals(2, workspace.getRoleDefinitions().size());
        assertEquals("沈砚", workspace.getRoleDefinitions().get(0).getRoleName());
        assertEquals("PLAYER", workspace.getRoleDefinitions().get(0).getRoleType());
        assertEquals(1, workspace.getClueDefinitions().size());
        assertEquals("染血木牌", workspace.getClueDefinitions().get(0).getTitle());
        assertEquals("node-1", workspace.getClueDefinitions().get(0).getRevealStageId());

        ScriptReleaseDTO releaseDTO = new ScriptReleaseDTO();
        releaseDTO.setVersionId(createResult.getInitialVersionId());
        releaseDTO.setReleaseNote("完成主链路演示");
        releaseDTO.setEnableMatching(Boolean.FALSE);

        ScriptReleaseResultVO releaseResult = service.submitRelease(createResult.getInitialVersionId(), releaseDTO);
        assertEquals(createResult.getInitialVersionId(), releaseResult.getVersionId());
        assertEquals("PENDING_REVIEW", releaseResult.getReleaseStatus());
        assertTrue(releaseResult.getReviewRequired());
    }

    @Test
    void shouldAllowScriptCreateAiAssistBeforeScriptIsPersisted() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        when(aiService.creatorAssist(any())).thenReturn(buildAiAssistTask(
                "REWRITE_SETTING",
                List.of("标题建议：长夜宫谋", "摘要建议：围绕礼制、权欲与旧案展开多方试探。")
        ));
        LarpCreatorServiceImpl service = createLoggedInService(aiService);

        AiAssistTaskCreateDTO aiDTO = new AiAssistTaskCreateDTO();
        aiDTO.setAssistType("REWRITE_SETTING");
        aiDTO.setScene("SCRIPT_CREATE");
        aiDTO.setWorldType("架空古风");
        aiDTO.setInstruction("我想把这个剧本改得更偏宫廷权谋。");
        aiDTO.setContextPayload(Map.of(
                "currentDraft",
                Map.of("title", "", "theme", "宫廷疑案", "worldType", "架空古风")
        ));

        AiAssistTaskVO assistTask = service.createAiAssistTask(aiDTO);

        assertNotNull(assistTask);
        verify(aiService).creatorAssist(argThat(request ->
                request.getScriptId() == null
                        && request.getScriptVersionId() == null
                        && request.getVersionId() == null
                        && "SCRIPT_CREATE".equals(request.getScene())
        ));
    }

    @Test
    void shouldPropagateClearAiErrorWhenCreatorAssistServiceIsUnavailable() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        when(aiService.creatorAssist(any())).thenThrow(
                new ClientException(
                        ErrorCodeEnum.AI_PROVIDER_UNAVAILABLE,
                        "AI 创作服务暂不可用，请先启动本地 ai-service。"
                )
        );
        LarpCreatorServiceImpl service = createLoggedInService(aiService);

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("锦衣夜宴");
        createDTO.setTheme("宫廷疑案");
        createDTO.setWorldType("架空古风");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(6);
        createDTO.setExpectedDurationMinutes(120);
        ScriptCreateResultVO createResult = service.createScript(createDTO);

        AiAssistTaskCreateDTO aiDTO = new AiAssistTaskCreateDTO();
        aiDTO.setScriptId(createResult.getScriptId());
        aiDTO.setScriptVersionId(createResult.getInitialVersionId());
        aiDTO.setAssistType("REWRITE_SETTING");
        aiDTO.setWorldType("架空古风");
        aiDTO.setInstruction("请生成三幕式国风剧情草稿");

        ClientException exception = assertThrows(ClientException.class, () -> service.createAiAssistTask(aiDTO));
        assertEquals("AI 创作服务暂不可用，请先启动本地 ai-service。", exception.getMessage());
    }

    @Test
    void shouldPreserveStructuredPlotSuggestionsInsteadOfRewritingFirstSuggestionFromSourceContext() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        when(aiService.creatorAssist(any())).thenReturn(buildAiAssistTask(
                "REWRITE_SETTING",
                List.of("节点建议：待补摘要", "节点类型：INVESTIGATION", "分支建议：完成夜宴后推进旧案调查。")
        ));
        LarpCreatorServiceImpl service = createLoggedInService(aiService);

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("锦衣夜宴");
        createDTO.setTheme("宫廷疑案");
        createDTO.setWorldType("架空古风");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(6);
        createDTO.setExpectedDurationMinutes(120);
        ScriptCreateResultVO createResult = service.createScript(createDTO);

        AiAssistTaskCreateDTO aiDTO = new AiAssistTaskCreateDTO();
        aiDTO.setScriptId(createResult.getScriptId());
        aiDTO.setScriptVersionId(createResult.getInitialVersionId());
        aiDTO.setAssistType("REWRITE_SETTING");
        aiDTO.setScene("PLOT_EDITOR");
        aiDTO.setWorldType("架空古风");
        aiDTO.setSourceText("夜宴、账册残页、祠堂对质");
        aiDTO.setInstruction("请补一个从夜宴到旧案调查的过渡。");
        aiDTO.setContextPayload(Map.of(
                "operationMode", "insert_after",
                "targetNodeId", "node-1",
                "insertAfterToNodeId", "node-2",
                "nodes", List.of(),
                "branches", List.of()
        ));

        AiAssistTaskVO assistTask = service.createAiAssistTask(aiDTO);

        assertEquals("节点建议：待补摘要", assistTask.getSuggestions().getFirst());
        assertEquals(
                List.of("节点建议：待补摘要", "节点类型：INVESTIGATION", "分支建议：完成夜宴后推进旧案调查。"),
                assistTask.getSuggestions()
        );
    }

    @Test
    void shouldRequireLoginBeforeCreatingScript() {
        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(mock(LarpInternalAiService.class)) {
            @Override
            protected Long currentUserId() {
                return null;
            }
        };

        ScriptCreateDTO createDTO = new ScriptCreateDTO();
        createDTO.setTitle("未登录剧本");
        createDTO.setTheme("国风悬疑");
        createDTO.setWorldType("架空古风");
        createDTO.setPlayerCountMin(4);
        createDTO.setPlayerCountMax(6);
        createDTO.setExpectedDurationMinutes(120);

        ClientException exception = assertThrows(ClientException.class, () -> service.createScript(createDTO));
        assertEquals("请先登录后再进入创作台。", exception.getMessage());
    }

    @Test
    void shouldRequireLoginBeforePagingCreatorScripts() {
        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(mock(LarpInternalAiService.class)) {
            @Override
            protected Long currentUserId() {
                return null;
            }
        };

        ClientException exception = assertThrows(ClientException.class, () -> service.pageMyScripts(new ScriptQueryDTO()));
        assertEquals("请先登录后再进入创作台。", exception.getMessage());
    }

    private LarpCreatorServiceImpl createLoggedInService(LarpInternalAiService aiService) {
        return new LarpCreatorServiceImpl(aiService) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };
    }

    private AiAssistTaskVO buildAiAssistTask(String assistType, List<String> suggestions) {
        AiAssistTaskVO vo = new AiAssistTaskVO();
        vo.setTaskId(3001L);
        vo.setAssistType(assistType);
        vo.setStatus("SUCCESS");
        vo.setSuggestions(suggestions);
        vo.setPreviewText(suggestions.getFirst());
        vo.setRiskNotes(List.of());
        return vo;
    }
}
