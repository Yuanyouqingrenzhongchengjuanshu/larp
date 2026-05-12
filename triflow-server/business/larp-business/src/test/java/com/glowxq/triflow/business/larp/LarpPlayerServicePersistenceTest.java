package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpPlotBranch;
import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import com.glowxq.triflow.business.larp.entity.LarpPlotNode;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpPlotBranchMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotClueMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotNodeMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptRoleMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.impl.LarpPlayerServiceImpl;
import com.glowxq.common.core.common.entity.BaseUserInfo;
import com.glowxq.common.core.common.exception.common.BusinessException;
import com.mybatisflex.core.paginate.Page;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LarpPlayerServicePersistenceTest {

    @Test
    void shouldExposeReleasedPersistedScriptToPlayerHallAndMatchingFlow() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5001L);
        script.setTitle("宫灯旧梦");
        script.setTheme("国风群像");
        script.setWorldType("架空古风");
        script.setSummary("上元灯会前夜，众人围绕旧案账册展开对峙。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(6);
        script.setExpectedDurationMinutes(120);
        script.setPublishStatus("RELEASED");
        script.setCurrentVersionId(9001L);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(9001L);
        version.setScriptId(5001L);
        version.setVersionNo(1);
        version.setReleaseStatus("RELEASED");
        version.setMatchingRequested(Boolean.TRUE);

        when(scriptMapper.selectByKeywordAndPublishStatus(null, "RELEASED")).thenReturn(List.of(script));
        when(scriptMapper.selectOneById(5001L)).thenReturn(script);
        when(versionMapper.selectOneById(9001L)).thenReturn(version);
        when(versionMapper.selectByScriptId(5001L)).thenReturn(List.of(version));

        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);

        Page<ScriptCardVO> page = service.pageScripts(new ScriptQueryDTO());
        ScriptCardVO card = page.getRecords().stream()
                .filter(item -> Long.valueOf(5001L).equals(item.getScriptId()))
                .findFirst()
                .orElseThrow();
        assertEquals("宫灯旧梦", card.getTitle());
        assertTrue(Boolean.TRUE.equals(card.getMatchAvailability()));

        ScriptDetailVO detail = service.getScriptDetail(5001L);
        assertEquals("宫灯旧梦", detail.getTitle());
        assertEquals("OPEN", detail.getEntryStatus());

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(5001L);
        dto.setAllowRelaxation(Boolean.TRUE);
        dto.setClientRequestId("persisted-script-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        assertEquals("PENDING_MATCH", created.getMatchStatus());
        assertEquals(5001L, created.getScriptId());
    }

    @Test
    void shouldRejectPlayerDetailForNonReleasedPersistedScript() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5002L);
        script.setTitle("未发布剧本");
        script.setPublishStatus("PENDING_REVIEW");

        when(scriptMapper.selectOneById(5002L)).thenReturn(script);

        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);

        assertThrows(BusinessException.class, () -> service.getScriptDetail(5002L));
    }

    @Test
    void shouldMatchFourNightWatchPlayersIntoOnePersistedRoom() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5013L);
        script.setTitle("夜巡血簿");
        script.setTheme("国风悬疑");
        script.setWorldType("历史演义");
        script.setSummary("夜巡、账册与对质。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(4);
        script.setExpectedDurationMinutes(90);
        script.setPublishStatus("RELEASED");
        script.setCurrentVersionId(9013L);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(9013L);
        version.setScriptId(5013L);
        version.setVersionNo(1);
        version.setReleaseStatus("RELEASED");
        version.setMatchingRequested(Boolean.TRUE);

        when(scriptMapper.selectOneById(5013L)).thenReturn(script);
        when(versionMapper.selectOneById(9013L)).thenReturn(version);
        when(versionMapper.selectByScriptId(5013L)).thenReturn(List.of(version));
        when(roleMapper.selectByVersionId(9013L)).thenReturn(List.of(
                role(1L, 9013L, "role-pei", "裴砚书", "PLAYER"),
                role(2L, 9013L, "role-shen", "沈观澜", "PLAYER"),
                role(3L, 9013L, "role-xie", "谢清词", "PLAYER"),
                role(4L, 9013L, "role-lu", "陆沉舟", "PLAYER"),
                role(5L, 9013L, "npc-geng", "更夫", "AI_NPC")
        ));
        when(plotNodeMapper.selectByVersionId(9013L)).thenReturn(List.of(
                node(11L, 9013L, "node-1", "夜巡导入", "OPENING", 1,
                        "长安灯会前夜，四名协查者在更房会合，更夫交出错置的夜巡木牌。"),
                node(12L, 9013L, "node-2", "调查追问", "INVESTIGATION", 2,
                        "玩家分头核对值夜册残页、封签账册与出入登记。")
        ));
        when(plotBranchMapper.selectByVersionId(9013L)).thenReturn(List.of(
                branch(21L, 9013L, "node-1", "node-2",
                        "开场证据闭环", "公开夜巡木牌并核对值夜册后，正式进入调查追问")
        ));
        when(plotClueMapper.selectByVersionId(9013L)).thenReturn(List.of(
                clue(31L, 9013L, "node-1", "夜巡木牌", "开场可见", "需要与更房口供互证")
        ));
        when(aiService.npcRespond(any())).thenReturn(npcReply());
        when(aiService.checkConsistency(any())).thenReturn(new ConsistencyCheckVO());

        UserAwareLarpPlayerService service = new UserAwareLarpPlayerService(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);
        injectField(service, "larpScriptRoleMapper", roleMapper);
        injectField(service, "larpPlotNodeMapper", plotNodeMapper);
        injectField(service, "larpPlotBranchMapper", plotBranchMapper);
        injectField(service, "larpPlotClueMapper", plotClueMapper);

        List<Long> playerUserIds = List.of(7101L, 7102L, 7103L, 7104L);
        List<MatchTicketVO> createdTickets = new ArrayList<>();
        for (Long playerUserId : playerUserIds) {
            service.setCurrentUserId(playerUserId);
            MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
            dto.setScriptId(5013L);
            dto.setAllowRelaxation(Boolean.TRUE);
            dto.setClientRequestId("night-watch-four-player-" + playerUserId);
            createdTickets.add(service.createMatchTicket(dto));
        }

        for (int round = 0; round < 7; round++) {
            for (int index = 0; index < createdTickets.size(); index++) {
                service.setCurrentUserId(playerUserIds.get(index));
                service.getMatchTicket(createdTickets.get(index).getTicketId());
            }
        }

        List<MatchTicketVO> matchedTickets = new ArrayList<>();
        for (int index = 0; index < createdTickets.size(); index++) {
            service.setCurrentUserId(playerUserIds.get(index));
            matchedTickets.add(service.getMatchTicket(createdTickets.get(index).getTicketId()));
        }

        assertTrue(matchedTickets.stream().allMatch(ticket -> "MATCHED".equals(ticket.getMatchStatus())));
        assertTrue(matchedTickets.stream().allMatch(ticket -> Integer.valueOf(4).equals(ticket.getRequiredPlayerCount())));
        assertTrue(matchedTickets.stream().allMatch(ticket -> Integer.valueOf(4).equals(ticket.getCurrentPlayerCount())));
        assertEquals(1, matchedTickets.stream().map(MatchTicketVO::getCandidateRoomId).distinct().count());
        assertEquals(1, matchedTickets.stream().map(MatchTicketVO::getCandidateSessionId).distinct().count());

        Long roomId = matchedTickets.get(0).getCandidateRoomId();
        Long sessionId = matchedTickets.get(0).getCandidateSessionId();
        Set<String> assignedRoleNames = new LinkedHashSet<>();
        for (Long playerUserId : playerUserIds) {
            service.setCurrentUserId(playerUserId);
            OpeningContextVO opening = service.getOpeningContext(roomId);
            assignedRoleNames.add(opening.getAssignedRole().getRoleName());
            assertEquals("夜巡血簿", script.getTitle());
            assertEquals(4, opening.getRoleNames().size());
            assertTrue(opening.getOpeningNarrative().contains("四名协查者"));
            assertTrue(opening.getVisibleClues().stream().anyMatch(item -> "夜巡木牌".equals(item.getTitle())));

            SessionContextVO context = service.getSessionContext(sessionId);
            assertEquals("夜巡导入", context.getCurrentStageName());
        }

        assertEquals(4, assignedRoleNames.size());
        assertTrue(assignedRoleNames.containsAll(List.of("裴砚书", "沈观澜", "谢清词", "陆沉舟")));
        SessionSettlementVO settlement = service.getSettlement(sessionId);
        assertEquals(4, settlement.getRoleOutcome().size());
    }

    @Test
    void shouldUseNightWatchSettlementForPersistedCreatorScript() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5010L);
        script.setTitle("夜巡血簿");
        script.setTheme("国风悬疑");
        script.setWorldType("历史演义");
        script.setSummary("夜巡、账册与对质。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(4);
        script.setExpectedDurationMinutes(90);
        script.setPublishStatus("RELEASED");
        script.setCurrentVersionId(9010L);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(9010L);
        version.setScriptId(5010L);
        version.setVersionNo(1);
        version.setReleaseStatus("RELEASED");
        version.setMatchingRequested(Boolean.TRUE);

        when(scriptMapper.selectOneById(5010L)).thenReturn(script);
        when(versionMapper.selectOneById(9010L)).thenReturn(version);
        when(versionMapper.selectByScriptId(5010L)).thenReturn(List.of(version));
        when(roleMapper.selectByVersionId(9010L)).thenReturn(List.of(
                role(1L, 9010L, "role-pei", "裴砚书", "PLAYER"),
                role(2L, 9010L, "role-shen", "沈观澜", "PLAYER"),
                role(3L, 9010L, "role-xie", "谢清词", "PLAYER"),
                role(4L, 9010L, "role-lu", "陆沉舟", "PLAYER")
        ));
        when(aiService.npcRespond(any())).thenReturn(npcReply());
        when(aiService.checkConsistency(any())).thenReturn(new ConsistencyCheckVO());

        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);
        injectField(service, "larpScriptRoleMapper", roleMapper);

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(5010L);
        dto.setAllowRelaxation(Boolean.TRUE);
        dto.setClientRequestId("persisted-night-watch-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        for (int i = 0; i < 6; i++) {
            service.getMatchTicket(created.getTicketId());
        }
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());

        OpeningContextVO opening = service.getOpeningContext(matched.getCandidateRoomId());
        SessionActionCreateDTO investigationAction = new SessionActionCreateDTO();
        investigationAction.setActorId(opening.getAssignedRole().getRoleId());
        investigationAction.setActionType("INSPECT");
        investigationAction.setContent("先核对夜巡木牌与值夜册残页，确认账房登记有问题。");
        service.submitAction(opening.getSessionId(), investigationAction);

        SessionActionCreateDTO confrontationAction = new SessionActionCreateDTO();
        confrontationAction.setActorId(opening.getAssignedRole().getRoleId());
        confrontationAction.setActionType("USE_CLUE");
        confrontationAction.setContent("公开账册残页和涂改登记，直接进入祠堂对质并指认真相。");
        service.submitAction(opening.getSessionId(), confrontationAction);

        SessionSettlementVO settlement = service.getSettlement(opening.getSessionId());
        assertEquals("真相成立", settlement.getEndingType());
        assertTrue(settlement.getCampResult().stream()
                .anyMatch(item -> "查明真相阵营".equals(item.getCampName()) && "胜利".equals(item.getResult())));
        assertTrue(settlement.getRoleOutcome().stream()
                .anyMatch(item -> "谢清词".equals(item.getRoleName()) && "未达成".equals(item.getResult())));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldLoadPersistedPlotGraphCluesAndBranchStateIntoRuntime() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5011L);
        script.setTitle("夜巡血簿");
        script.setTheme("国风悬疑");
        script.setWorldType("历史演义");
        script.setSummary("夜巡、账册与对质。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(4);
        script.setExpectedDurationMinutes(90);
        script.setPublishStatus("RELEASED");
        script.setCurrentVersionId(9011L);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(9011L);
        version.setScriptId(5011L);
        version.setVersionNo(1);
        version.setReleaseStatus("RELEASED");
        version.setMatchingRequested(Boolean.TRUE);

        when(scriptMapper.selectOneById(5011L)).thenReturn(script);
        when(versionMapper.selectOneById(9011L)).thenReturn(version);
        when(versionMapper.selectByScriptId(5011L)).thenReturn(List.of(version));
        when(roleMapper.selectByVersionId(9011L)).thenReturn(List.of(
                role(1L, 9011L, "role-pei", "裴砚书", "PLAYER"),
                role(2L, 9011L, "role-shen", "沈观澜", "PLAYER"),
                role(3L, 9011L, "role-xie", "谢清词", "PLAYER"),
                role(4L, 9011L, "role-lu", "陆沉舟", "PLAYER"),
                role(5L, 9011L, "npc-geng", "更夫", "AI_NPC")
        ));
        when(plotNodeMapper.selectByVersionId(9011L)).thenReturn(List.of(
                node(11L, 9011L, "node-1", "夜巡导入", "OPENING", 1,
                        "长安灯会前夜，四名协查者在更房会合，更夫交出错置的夜巡木牌。"),
                node(12L, 9011L, "node-2", "调查追问", "INVESTIGATION", 2,
                        "玩家分头核对值夜册残页、封签账册与出入登记。"),
                node(13L, 9011L, "node-3", "祠堂对质", "CONFRONTATION", 3,
                        "祠堂对质开始，玩家公开木牌、残页和登记改动。")
        ));
        when(plotBranchMapper.selectByVersionId(9011L)).thenReturn(List.of(
                branch(21L, 9011L, "node-1", "node-2",
                        "开场证据闭环", "公开夜巡木牌并核对值夜册后，正式进入调查追问"),
                branch(22L, 9011L, "node-2", "node-3",
                        "账册冲突闭环", "账册残页、封签痕迹与登记冲突形成闭环后，进入祠堂对质")
        ));
        when(plotClueMapper.selectByVersionId(9011L)).thenReturn(List.of(
                clue(31L, 9011L, "node-1", "夜巡木牌", "开场可见", "需要与更房口供互证"),
                clue(32L, 9011L, "node-1", "更房口供冲突", "二次质询后公开", "需与夜巡木牌核对"),
                clue(33L, 9011L, "node-2", "值夜册残页", "调查阶段公开", "需与账册一并解释"),
                clue(34L, 9011L, "node-2", "重贴封签账册", "调查阶段公开", "需由老仆确认")
        ));
        when(aiService.npcRespond(any())).thenReturn(npcReply());
        when(aiService.checkConsistency(any())).thenReturn(new ConsistencyCheckVO());

        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);
        injectField(service, "larpScriptRoleMapper", roleMapper);
        injectField(service, "larpPlotNodeMapper", plotNodeMapper);
        injectField(service, "larpPlotBranchMapper", plotBranchMapper);
        injectField(service, "larpPlotClueMapper", plotClueMapper);

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(5011L);
        dto.setAllowRelaxation(Boolean.TRUE);
        dto.setClientRequestId("persisted-plot-runtime");

        MatchTicketVO created = service.createMatchTicket(dto);
        for (int i = 0; i < 6; i++) {
            service.getMatchTicket(created.getTicketId());
        }
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());

        OpeningContextVO opening = service.getOpeningContext(matched.getCandidateRoomId());
        assertTrue(opening.getOpeningNarrative().contains("长安灯会前夜"));
        assertTrue(opening.getVisibleClues().stream().anyMatch(item -> "夜巡木牌".equals(item.getTitle())));
        assertTrue(opening.getVisibleClues().stream().anyMatch(item -> "更房口供冲突".equals(item.getTitle())));

        SessionContextVO initialSession = service.getSessionContext(opening.getSessionId());
        assertEquals("夜巡导入", initialSession.getCurrentStageName());

        SessionActionCreateDTO investigationAction = new SessionActionCreateDTO();
        investigationAction.setActorId(opening.getAssignedRole().getRoleId());
        investigationAction.setActionType("INSPECT");
        investigationAction.setContent("先公开夜巡木牌，再核对值夜册。");
        service.submitAction(opening.getSessionId(), investigationAction);

        SessionContextVO investigationSession = service.getSessionContext(opening.getSessionId());
        assertEquals("调查追问", investigationSession.getCurrentStageName());
        assertTrue(investigationSession.getVisibleClues().stream()
                .anyMatch(item -> "值夜册残页".equals(item.getTitle())));
        assertTrue(investigationSession.getVisibleClues().stream()
                .anyMatch(item -> "重贴封签账册".equals(item.getTitle())));

        ArgumentCaptor<NpcRespondRequestDTO> requestCaptor = ArgumentCaptor.forClass(NpcRespondRequestDTO.class);
        verify(aiService).npcRespond(requestCaptor.capture());
        Map<String, Object> branchState = (Map<String, Object>) requestCaptor.getValue()
                .getHardState()
                .get("branchState");
        assertEquals("node-1", branchState.get("currentNodeCode"));
        assertTrue(((List<String>) branchState.get("availableTriggerRules"))
                .contains("公开夜巡木牌并核对值夜册后，正式进入调查追问"));
    }

    @Test
    void shouldChooseOneOfThreeMainBranchesFromPlayerChoice() throws Exception {
        LarpInternalAiService aiService = mock(LarpInternalAiService.class);
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpScriptRoleMapper roleMapper = mock(LarpScriptRoleMapper.class);
        LarpPlotNodeMapper plotNodeMapper = mock(LarpPlotNodeMapper.class);
        LarpPlotBranchMapper plotBranchMapper = mock(LarpPlotBranchMapper.class);
        LarpPlotClueMapper plotClueMapper = mock(LarpPlotClueMapper.class);

        LarpScript script = new LarpScript();
        script.setId(5012L);
        script.setTitle("夜巡血簿");
        script.setTheme("国风悬疑");
        script.setWorldType("历史演义");
        script.setSummary("夜巡、多分支与终局选择。");
        script.setPlayerCountMin(4);
        script.setPlayerCountMax(4);
        script.setExpectedDurationMinutes(90);
        script.setPublishStatus("RELEASED");
        script.setCurrentVersionId(9012L);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(9012L);
        version.setScriptId(5012L);
        version.setVersionNo(1);
        version.setReleaseStatus("RELEASED");
        version.setMatchingRequested(Boolean.TRUE);

        when(scriptMapper.selectOneById(5012L)).thenReturn(script);
        when(versionMapper.selectOneById(9012L)).thenReturn(version);
        when(versionMapper.selectByScriptId(5012L)).thenReturn(List.of(version));
        when(roleMapper.selectByVersionId(9012L)).thenReturn(List.of(
                role(1L, 9012L, "role-pei", "裴砚书", "PLAYER"),
                role(2L, 9012L, "role-shen", "沈观澜", "PLAYER"),
                role(3L, 9012L, "role-xie", "谢清词", "PLAYER"),
                role(4L, 9012L, "role-lu", "陆沉舟", "PLAYER"),
                role(5L, 9012L, "npc-geng", "更夫", "AI_NPC")
        ));
        when(plotNodeMapper.selectByVersionId(9012L)).thenReturn(List.of(
                node(11L, 9012L, "node-opening", "夜巡导入", "OPENING", 1,
                        "四名协查者在更房会合，夜巡木牌被交到众人手中。"),
                node(12L, 9012L, "node-investigation", "调查追问", "INVESTIGATION", 2,
                        "玩家需要围绕血簿、账册和口供作出选择。"),
                node(13L, 9012L, "ending-truth", "真相大白", "ENDING", 3,
                        "公开账册并指认谢清词，真相线成立。"),
                node(14L, 9012L, "ending-mercy", "情义两难", "ENDING", 4,
                        "保护同伴并隐瞒血簿，情感线成立。"),
                node(15L, 9012L, "ending-false", "误入歧途", "ENDING", 5,
                        "错信伪造口供，误判线成立。")
        ));
        when(plotBranchMapper.selectByVersionId(9012L)).thenReturn(List.of(
                branch(21L, 9012L, "node-opening", "node-investigation",
                        "进入调查", "公开夜巡木牌并核对值夜册后，进入调查追问"),
                branch(22L, 9012L, "node-investigation", "ending-truth",
                        "真相大白", "公开账册并指认谢清词藏起血簿"),
                branch(23L, 9012L, "node-investigation", "ending-mercy",
                        "情义两难", "保护同伴并隐瞒血簿"),
                branch(24L, 9012L, "node-investigation", "ending-false",
                        "误入歧途", "错信伪造口供并放走真凶")
        ));
        when(plotClueMapper.selectByVersionId(9012L)).thenReturn(List.of(
                clue(31L, 9012L, "node-opening", "夜巡木牌", "开场可见", "需要与值夜册互证"),
                clue(32L, 9012L, "node-investigation", "血簿残页", "调查阶段公开", "决定终局分支")
        ));
        when(aiService.npcRespond(any())).thenReturn(npcReply());
        when(aiService.checkConsistency(any())).thenReturn(new ConsistencyCheckVO());

        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);
        injectField(service, "larpScriptMapper", scriptMapper);
        injectField(service, "larpScriptVersionMapper", versionMapper);
        injectField(service, "larpScriptRoleMapper", roleMapper);
        injectField(service, "larpPlotNodeMapper", plotNodeMapper);
        injectField(service, "larpPlotBranchMapper", plotBranchMapper);
        injectField(service, "larpPlotClueMapper", plotClueMapper);

        NpcResponseVO truth = chooseBranch(service, "branch-truth",
                "我选择公开账册并指认谢清词藏起血簿。");
        NpcResponseVO mercy = chooseBranch(service, "branch-mercy",
                "我决定保护同伴并隐瞒血簿，把调查停在情义两难。");
        NpcResponseVO falseEnding = chooseBranch(service, "branch-false",
                "我错信伪造口供并放走真凶，接受误入歧途的结果。");

        assertEquals("ending-truth", truth.getNextNodeCode());
        assertEquals("真相大白", truth.getStageTransition().getToStageName());
        assertEquals("ending-mercy", mercy.getNextNodeCode());
        assertEquals("情义两难", mercy.getStageTransition().getToStageName());
        assertEquals("ending-false", falseEnding.getNextNodeCode());
        assertEquals("误入歧途", falseEnding.getStageTransition().getToStageName());
        assertEquals("stage-ending", truth.getStageTransition().getToStageId());
        assertEquals("stage-ending", mercy.getStageTransition().getToStageId());
        assertEquals("stage-ending", falseEnding.getStageTransition().getToStageId());
        assertTrue(Boolean.TRUE.equals(truth.getSettlementReady()));
        assertTrue(Boolean.TRUE.equals(mercy.getSettlementReady()));
        assertTrue(Boolean.TRUE.equals(falseEnding.getSettlementReady()));
    }

    private NpcResponseVO chooseBranch(LarpPlayerServiceImpl service, String requestPrefix, String choiceContent) {
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(5012L);
        dto.setAllowRelaxation(Boolean.TRUE);
        dto.setClientRequestId(requestPrefix + "-ticket");

        MatchTicketVO created = service.createMatchTicket(dto);
        for (int i = 0; i < 6; i++) {
            service.getMatchTicket(created.getTicketId());
        }
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO opening = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO investigationAction = new SessionActionCreateDTO();
        investigationAction.setActorId(opening.getAssignedRole().getRoleId());
        investigationAction.setActionType("INSPECT");
        investigationAction.setContent("先公开夜巡木牌并核对值夜册，进入调查追问。");
        investigationAction.setClientRequestId(requestPrefix + "-investigation");
        service.submitAction(opening.getSessionId(), investigationAction);

        SessionActionCreateDTO branchAction = new SessionActionCreateDTO();
        branchAction.setActorId(opening.getAssignedRole().getRoleId());
        branchAction.setActionType("USE_CLUE");
        branchAction.setContent(choiceContent);
        branchAction.setExpectedStageId("stage-investigation");
        branchAction.setClientRequestId(requestPrefix + "-choice");
        return service.submitAction(opening.getSessionId(), branchAction);
    }

    private LarpScriptRole role(Long id, Long versionId, String roleCode, String roleName, String roleType) {
        LarpScriptRole role = new LarpScriptRole();
        role.setId(id);
        role.setScriptVersionId(versionId);
        role.setRoleCode(roleCode);
        role.setRoleName(roleName);
        role.setRoleType(roleType);
        role.setNpcEnabled(0);
        role.setPublicSetting(roleName + " 公开设定");
        role.setPrivateSetting(roleName + " 私有设定");
        role.setSpeakingStyle("克制沉稳");
        return role;
    }

    private NpcResponseVO npcReply() {
        NpcResponseVO responseVO = new NpcResponseVO();
        responseVO.setRequestId("test-request");
        responseVO.setReplyText("更夫承认昨夜有人临时更换过巡更木牌。");
        responseVO.setResponseMode("IN_CHARACTER");
        responseVO.setRiskNotice("");
        responseVO.setMemoryWrites(List.of());
        responseVO.setClueUpdates(List.of());
        responseVO.setNpcReplies(List.of());
        return responseVO;
    }

    private LarpPlotNode node(
            Long id,
            Long versionId,
            String nodeCode,
            String nodeTitle,
            String nodeType,
            Integer stageOrder,
            String summary
    ) {
        LarpPlotNode node = new LarpPlotNode();
        node.setId(id);
        node.setScriptVersionId(versionId);
        node.setNodeCode(nodeCode);
        node.setNodeTitle(nodeTitle);
        node.setNodeType(nodeType);
        node.setStageOrder(stageOrder);
        node.setSummary(summary);
        return node;
    }

    private LarpPlotBranch branch(
            Long id,
            Long versionId,
            String fromNodeCode,
            String toNodeCode,
            String branchTitle,
            String triggerRule
    ) {
        LarpPlotBranch branch = new LarpPlotBranch();
        branch.setId(id);
        branch.setScriptVersionId(versionId);
        branch.setFromNodeCode(fromNodeCode);
        branch.setToNodeCode(toNodeCode);
        branch.setBranchTitle(branchTitle);
        branch.setTriggerRule(triggerRule);
        return branch;
    }

    private LarpPlotClue clue(
            Long id,
            Long versionId,
            String revealStageCode,
            String clueTitle,
            String visibilityScope,
            String verifyRule
    ) {
        LarpPlotClue clue = new LarpPlotClue();
        clue.setId(id);
        clue.setScriptVersionId(versionId);
        clue.setRevealStageCode(revealStageCode);
        clue.setClueCode(clueTitle);
        clue.setClueTitle(clueTitle);
        clue.setVisibilityScope(visibilityScope);
        clue.setVerifyRule(verifyRule);
        return clue;
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Class<?> currentClass = target.getClass();
        Field field = null;
        while (currentClass != null && field == null) {
            try {
                field = currentClass.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                currentClass = currentClass.getSuperclass();
            }
        }
        if (field == null) {
            throw new NoSuchFieldException(fieldName);
        }
        field.setAccessible(true);
        field.set(target, value);
    }

    private static class UserAwareLarpPlayerService extends LarpPlayerServiceImpl {

        private Long currentUserId;

        UserAwareLarpPlayerService(LarpInternalAiService larpInternalAiService) {
            super(larpInternalAiService);
        }

        void setCurrentUserId(Long currentUserId) {
            this.currentUserId = currentUserId;
        }

        @Override
        protected Long currentUserId() {
            return currentUserId;
        }

        @Override
        protected BaseUserInfo currentUserInfo() {
            return null;
        }
    }
}
