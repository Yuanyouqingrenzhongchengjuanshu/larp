package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.entity.LarpPlotBranch;
import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import com.glowxq.triflow.business.larp.entity.LarpPlotNode;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpPlotBranchMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotClueMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotNodeMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptRoleMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleSaveDTO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCreateResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptVersionWorkspaceVO;
import com.glowxq.common.core.common.exception.common.ClientException;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.impl.LarpCreatorServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LarpCreatorServicePersistenceTest {

    @Test
    void shouldPersistCreatorIdWhenCurrentUserCreatesScript() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        final LarpScript[] insertedScript = new LarpScript[1];
        doAnswer(invocation -> {
            LarpScript entity = invocation.getArgument(0);
            insertedScript[0] = entity;
            entity.setId(1001L);
            return 1;
        }).when(scriptMapper).insert(any(LarpScript.class));
        doAnswer(invocation -> {
            LarpScriptVersion entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        }).when(versionMapper).insert(any(LarpScriptVersion.class));

        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };

        ScriptCreateDTO dto = new ScriptCreateDTO();
        dto.setTitle("锦衣夜宴");
        dto.setTheme("宫廷疑案");
        dto.setWorldType("架空古风");
        dto.setPlayerCountMin(4);
        dto.setPlayerCountMax(6);
        dto.setExpectedDurationMinutes(120);

        service.createScript(dto);

        assertEquals(2002L, insertedScript[0].getCreatorId());
    }

    @Test
    void shouldOnlyPageOwnScriptsForRegularCreator() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LocalDateTime now = LocalDateTime.now();
        LarpScript ownScript = new LarpScript();
        ownScript.setId(1001L);
        ownScript.setTitle("锦衣夜宴");
        ownScript.setTheme("宫廷疑案");
        ownScript.setWorldType("架空古风");
        ownScript.setCreatorId(2002L);
        ownScript.setPublishStatus("DRAFT");
        ownScript.setUpdateTime(now.plusMinutes(2));

        LarpScript otherScript = new LarpScript();
        otherScript.setId(1002L);
        otherScript.setTitle("山雨戏灯");
        otherScript.setTheme("江湖悬案");
        otherScript.setWorldType("架空国风");
        otherScript.setCreatorId(3003L);
        otherScript.setPublishStatus("DRAFT");
        otherScript.setUpdateTime(now.plusMinutes(1));

        LarpScript secondOwnScript = new LarpScript();
        secondOwnScript.setId(1003L);
        secondOwnScript.setTitle("风雪旧案");
        secondOwnScript.setTheme("国风悬疑");
        secondOwnScript.setWorldType("架空古风");
        secondOwnScript.setCreatorId(2002L);
        secondOwnScript.setPublishStatus("DRAFT");
        secondOwnScript.setUpdateTime(now);

        when(scriptMapper.selectByKeyword(null)).thenReturn(List.of(ownScript, otherScript, secondOwnScript));

        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };

        ScriptQueryDTO query = new ScriptQueryDTO();
        var page = service.pageMyScripts(query);

        assertEquals(2L, page.getTotalRow());
        assertEquals(2, page.getRecords().size());
        assertEquals("锦衣夜宴", page.getRecords().getFirst().getTitle());
        assertTrue(page.getRecords().stream().allMatch(item ->
                "锦衣夜宴".equals(item.getTitle()) || "风雪旧案".equals(item.getTitle())));
    }

    @Test
    void shouldFilterOwnScriptsByStatusWhenQuerySpecifiesStatus() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LocalDateTime now = LocalDateTime.now();
        LarpScript ownDraft = new LarpScript();
        ownDraft.setId(1001L);
        ownDraft.setTitle("锦衣夜宴");
        ownDraft.setTheme("宫廷疑案");
        ownDraft.setWorldType("架空古风");
        ownDraft.setCreatorId(2002L);
        ownDraft.setPublishStatus("DRAFT");
        ownDraft.setUpdateTime(now.plusMinutes(2));

        LarpScript ownReleased = new LarpScript();
        ownReleased.setId(1002L);
        ownReleased.setTitle("风雪旧案");
        ownReleased.setTheme("国风悬疑");
        ownReleased.setWorldType("架空古风");
        ownReleased.setCreatorId(2002L);
        ownReleased.setPublishStatus("RELEASED");
        ownReleased.setUpdateTime(now.plusMinutes(1));

        when(scriptMapper.selectByKeyword(null)).thenReturn(List.of(ownDraft, ownReleased));

        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };

        ScriptQueryDTO query = new ScriptQueryDTO();
        query.setStatus("RELEASED");
        var page = service.pageMyScripts(query);

        assertEquals(1L, page.getTotalRow());
        assertEquals(1, page.getRecords().size());
        assertEquals("风雪旧案", page.getRecords().getFirst().getTitle());
    }

    @Test
    void shouldAllowAdminToPageAllScripts() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LocalDateTime now = LocalDateTime.now();
        LarpScript ownScript = new LarpScript();
        ownScript.setId(1001L);
        ownScript.setTitle("锦衣夜宴");
        ownScript.setTheme("宫廷疑案");
        ownScript.setWorldType("架空古风");
        ownScript.setCreatorId(2002L);
        ownScript.setPublishStatus("DRAFT");
        ownScript.setUpdateTime(now.plusMinutes(2));

        LarpScript otherScript = new LarpScript();
        otherScript.setId(1002L);
        otherScript.setTitle("山雨戏灯");
        otherScript.setTheme("江湖悬案");
        otherScript.setWorldType("架空国风");
        otherScript.setCreatorId(3003L);
        otherScript.setPublishStatus("RELEASED");
        otherScript.setUpdateTime(now.plusMinutes(1));

        when(scriptMapper.selectByKeyword(null)).thenReturn(List.of(ownScript, otherScript));

        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected boolean currentUserCanViewAllScripts() {
                return true;
            }

            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };

        var page = service.pageMyScripts(new ScriptQueryDTO());

        assertEquals(2L, page.getTotalRow());
        assertEquals(2, page.getRecords().size());
    }

    @Test
    void shouldDenyAccessToOtherCreatorsScriptDetail() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LarpScript otherScript = new LarpScript();
        otherScript.setId(1002L);
        otherScript.setTitle("山雨戏灯");
        otherScript.setTheme("江湖悬案");
        otherScript.setWorldType("架空国风");
        otherScript.setCreatorId(3003L);
        when(scriptMapper.selectOneById(1002L)).thenReturn(otherScript);

        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };

        assertThrows(ClientException.class, () -> service.getScriptDetail(1002L));
    }

    @Test
    void shouldPersistScriptAndInitialVersionThroughMappers() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        doAnswer(invocation -> {
            LarpScript entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        }).when(scriptMapper).insert(any(LarpScript.class));
        doAnswer(invocation -> {
            LarpScriptVersion entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        }).when(versionMapper).insert(any(LarpScriptVersion.class));

        LarpCreatorServiceImpl service = createLoggedInService(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        );

        ScriptCreateDTO dto = new ScriptCreateDTO();
        dto.setTitle("锦衣夜宴");
        dto.setTheme("宫廷疑案");
        dto.setWorldType("架空古风");
        dto.setSummary("一场夜宴中，众人被迫在礼法与私欲之间抉择。");
        dto.setPlayerCountMin(4);
        dto.setPlayerCountMax(6);
        dto.setExpectedDurationMinutes(120);

        ScriptCreateResultVO result = service.createScript(dto);

        assertEquals(1001L, result.getScriptId());
        assertEquals(2001L, result.getInitialVersionId());
        verify(scriptMapper).insert(any(LarpScript.class));
        verify(versionMapper).insert(any(LarpScriptVersion.class));
        verify(scriptMapper).update(any(LarpScript.class));
    }

    @Test
    void shouldReplacePersistedDraftsAndReleaseState() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(2001L);
        version.setScriptId(1001L);
        version.setVersionNo(1);
        version.setReleaseStatus("DRAFT");
        when(versionMapper.selectOneById(2001L)).thenReturn(version);

        LarpCreatorServiceImpl service = createLoggedInService(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        );

        ScriptRoleSaveDTO role = new ScriptRoleSaveDTO();
        role.setRoleName("沈砚");
        role.setRoleType("PLAYER");
        role.setPublicSetting("礼部侍郎之子。");
        ScriptRoleBatchSaveDTO roleBatchSaveDTO = new ScriptRoleBatchSaveDTO();
        roleBatchSaveDTO.setVersionId(2001L);
        roleBatchSaveDTO.setRoles(List.of(role));

        assertTrue(service.saveRoles(2001L, roleBatchSaveDTO));
        verify(roleMapper).deleteByVersionId(2001L);
        verify(roleMapper).insert(any(LarpScriptRole.class));

        PlotGraphSaveDTO.PlotNodeItem node = new PlotGraphSaveDTO.PlotNodeItem();
        node.setNodeId("node-1");
        node.setNodeType("OPENING");
        node.setStageOrder(1);
        node.setSummary("夜宴开场");
        PlotGraphSaveDTO.PlotBranchItem branch = new PlotGraphSaveDTO.PlotBranchItem();
        branch.setBranchId("branch-1");
        branch.setFromNodeId("node-1");
        branch.setToNodeId("node-2");
        branch.setTriggerRule("进入下一幕");
        PlotGraphSaveDTO plotGraphSaveDTO = new PlotGraphSaveDTO();
        plotGraphSaveDTO.setVersionId(2001L);
        plotGraphSaveDTO.setNodes(List.of(node));
        plotGraphSaveDTO.setBranches(List.of(branch));

        assertTrue(service.savePlotGraph(2001L, plotGraphSaveDTO));
        verify(plotBranchMapper).deleteByVersionId(2001L);
        verify(plotNodeMapper).deleteByVersionId(2001L);
        verify(plotNodeMapper).insert(any(LarpPlotNode.class));
        verify(plotBranchMapper).insert(any(LarpPlotBranch.class));

        PlotClueSaveDTO clue = new PlotClueSaveDTO();
        clue.setClueId("clue-1");
        clue.setTitle("染血木牌");
        clue.setRevealStageId("node-1");
        clue.setVisibilityRule("第一幕搜证后可见");
        PlotClueBatchSaveDTO clueBatchSaveDTO = new PlotClueBatchSaveDTO();
        clueBatchSaveDTO.setVersionId(2001L);
        clueBatchSaveDTO.setClues(List.of(clue));

        assertTrue(service.saveClues(2001L, clueBatchSaveDTO));
        verify(plotClueMapper).deleteByVersionId(2001L);
        verify(plotClueMapper).insert(any(LarpPlotClue.class));

        ScriptReleaseDTO releaseDTO = new ScriptReleaseDTO();
        releaseDTO.setVersionId(2001L);
        releaseDTO.setReleaseNote("完成主链路演示");
        releaseDTO.setEnableMatching(Boolean.TRUE);
        service.submitRelease(2001L, releaseDTO);

        verify(versionMapper, atLeastOnce()).update(any(LarpScriptVersion.class));
    }

    @Test
    void shouldBuildDetailAndWorkspaceFromPersistedEntities() {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LocalDateTime now = LocalDateTime.now();
        LarpScript script = new LarpScript();
        script.setId(1001L);
        script.setTitle("锦衣夜宴");
        script.setTheme("宫廷疑案");
        script.setWorldType("架空古风");
        script.setSummary("一场夜宴中，众人被迫在礼法与私欲之间抉择。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(6);
        script.setExpectedDurationMinutes(120);
        script.setCreatorId(2002L);
        script.setPublishStatus("DRAFT");
        script.setCurrentVersionId(2001L);
        script.setUpdateTime(now);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(2001L);
        version.setScriptId(1001L);
        version.setVersionNo(1);
        version.setReleaseStatus("DRAFT");
        version.setUpdateTime(now);

        when(scriptMapper.selectOneById(1001L)).thenReturn(script);
        when(versionMapper.selectByScriptId(1001L)).thenReturn(List.of(version));
        when(versionMapper.selectOneById(2001L)).thenReturn(version);
        when(roleMapper.countByVersionId(2001L)).thenReturn(2L);
        when(plotNodeMapper.countByVersionId(2001L)).thenReturn(3L);
        when(plotBranchMapper.countByVersionId(2001L)).thenReturn(1L);
        when(plotClueMapper.countByVersionId(2001L)).thenReturn(1L);

        LarpScriptRole role = new LarpScriptRole();
        role.setScriptVersionId(2001L);
        role.setRoleCode("role-1");
        role.setRoleName("沈砚");
        role.setRoleType("PLAYER");
        role.setPublicSetting("礼部侍郎之子。");
        role.setPrivateSetting("暗查旧案。");
        role.setSpeakingStyle("克制沉稳");
        role.setGoalsJson("查清账册来源");
        role.setTaboosJson("不能暴露家族旧事");
        when(roleMapper.selectByVersionId(2001L)).thenReturn(List.of(role));

        LarpPlotNode plotNode = new LarpPlotNode();
        plotNode.setScriptVersionId(2001L);
        plotNode.setNodeCode("node-1");
        plotNode.setNodeType("OPENING");
        plotNode.setStageOrder(1);
        plotNode.setSummary("夜宴开场");
        when(plotNodeMapper.selectByVersionId(2001L)).thenReturn(List.of(plotNode));

        LarpPlotBranch plotBranch = new LarpPlotBranch();
        plotBranch.setScriptVersionId(2001L);
        plotBranch.setBranchCode("branch-1");
        plotBranch.setFromNodeCode("node-1");
        plotBranch.setToNodeCode("node-2");
        plotBranch.setTriggerRule("公开追问后进入调查");
        when(plotBranchMapper.selectByVersionId(2001L)).thenReturn(List.of(plotBranch));

        LarpPlotClue clue = new LarpPlotClue();
        clue.setScriptVersionId(2001L);
        clue.setClueCode("clue-1");
        clue.setClueTitle("染血木牌");
        clue.setRevealStageCode("node-1");
        clue.setVisibilityScope("第一幕搜证后可见");
        clue.setVerifyRule("与账册残页对照后生效");
        when(plotClueMapper.selectByVersionId(2001L)).thenReturn(List.of(clue));

        LarpCreatorServiceImpl service = createLoggedInService(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        );

        ScriptDetailVO detail = service.getScriptDetail(1001L);
        ScriptVersionWorkspaceVO workspace = service.getVersionWorkspace(2001L);

        assertEquals("锦衣夜宴", detail.getTitle());
        assertEquals("架空古风", detail.getWorldType());
        assertEquals(2001L, detail.getCurrentEditableVersionId());
        assertEquals(1, detail.getVersions().size());

        assertEquals(2, workspace.getRoleCount());
        assertEquals(3, workspace.getPlotNodeCount());
        assertEquals(1, workspace.getPlotBranchCount());
        assertEquals(1, workspace.getClueCount());
        assertEquals(100, workspace.getCompletionRate());
        assertEquals(1, workspace.getPlotNodes().size());
        assertEquals("node-1", workspace.getPlotNodes().get(0).getNodeId());
        assertEquals(1, workspace.getPlotBranches().size());
        assertEquals("branch-1", workspace.getPlotBranches().get(0).getBranchId());
        assertEquals(1, workspace.getRoleDefinitions().size());
        assertEquals("沈砚", workspace.getRoleDefinitions().get(0).getRoleName());
        assertEquals(1, workspace.getClueDefinitions().size());
        assertEquals("染血木牌", workspace.getClueDefinitions().get(0).getTitle());
    }

    private LarpCreatorServiceImpl createLoggedInService(
            LarpInternalAiService aiService,
            LarpScriptMapper scriptMapper,
            LarpScriptVersionMapper versionMapper,
            LarpScriptRoleMapper roleMapper,
            LarpPlotNodeMapper plotNodeMapper,
            LarpPlotBranchMapper plotBranchMapper,
            LarpPlotClueMapper plotClueMapper) {
        return new LarpCreatorServiceImpl(
                aiService,
                scriptMapper,
                versionMapper,
                roleMapper,
                plotNodeMapper,
                plotBranchMapper,
                plotClueMapper
        ) {
            @Override
            protected Long currentUserId() {
                return 2002L;
            }
        };
    }
}
