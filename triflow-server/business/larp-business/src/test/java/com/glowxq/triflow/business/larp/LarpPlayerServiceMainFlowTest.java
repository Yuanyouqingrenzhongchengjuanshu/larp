package com.glowxq.triflow.business.larp;

import com.glowxq.common.core.common.exception.common.BusinessException;
import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionTimelineQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.runtime.LarpRuntimeStateStore;
import com.glowxq.triflow.business.larp.service.runtime.LarpSessionRuntimeSnapshot;
import com.glowxq.triflow.business.larp.service.impl.LarpPlayerServiceImpl;
import com.mybatisflex.core.paginate.Page;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class LarpPlayerServiceMainFlowTest {

    @Test
    void shouldExposeLobbyScriptsForPlayerHall() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();

        Page<ScriptCardVO> page = service.pageScripts(new ScriptQueryDTO());

        assertFalse(page.getRecords().isEmpty());
        ScriptCardVO firstCard = page.getRecords().getFirst();
        assertNotNull(firstCard.getScriptId());
        assertNotNull(firstCard.getWorldType());
        assertNotNull(firstCard.getExpectedDurationMinutes());
        assertNotNull(firstCard.getMatchAvailability());
    }

    @Test
    void shouldNormalizeCreatorNpcRoleTypeForRuntimeNpcSelection() throws Exception {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        LarpScriptRole source = new LarpScriptRole();
        source.setRoleCode("npc-watchman-aqi");
        source.setRoleName("更夫阿戚");
        source.setRoleType("NPC");
        source.setPublicSetting("负责灯影巷三更报时，看见过谁离开当铺。");
        source.setSpeakingStyle("短句、谨慎，只在被问到三更、灯牌、离开时间时补充口供。");

        Method toRoleProfile = LarpPlayerServiceImpl.class.getDeclaredMethod("toRoleProfile", LarpScriptRole.class);
        toRoleProfile.setAccessible(true);
        Object roleProfile = toRoleProfile.invoke(service, source);
        Method roleType = roleProfile.getClass().getDeclaredMethod("roleType");
        roleType.setAccessible(true);

        assertEquals("AI_NPC", roleType.invoke(roleProfile));
    }

    @Test
    void shouldAdvancePersistedScriptToConfrontationWithScriptEvidenceClues() throws Exception {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        SessionContextVO session = new SessionContextVO();
        session.setCurrentStageId("stage-investigation");
        session.setVisibleClues(List.of(
                visibleClue("clue-ledger-page-seven", "账册第七页撕痕", "VISIBLE"),
                visibleClue("clue-old-contract-fragment", "旧契残页", "DISCOVERED"),
                visibleClue("clue-third-watch-testimony", "三更口供", "DISCOVERED")
        ));

        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActionType("USE_CLUE");
        action.setContent("我公开旧契残页和三更口供，要求祠灯对质并指认陆青瓷藏契。");

        NpcResponseVO aiResponse = new NpcResponseVO();
        Method shouldAdvanceToConfrontation = LarpPlayerServiceImpl.class.getDeclaredMethod(
                "shouldAdvanceToConfrontation",
                SessionContextVO.class,
                SessionActionCreateDTO.class,
                NpcResponseVO.class
        );
        shouldAdvanceToConfrontation.setAccessible(true);

        assertEquals(Boolean.TRUE, shouldAdvanceToConfrontation.invoke(service, session, action, aiResponse));
    }

    @Test
    void shouldCompleteSuccessfulMatchFlowAndReturnOpeningContext() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setExperienceLevel("NEW_PLAYER");
        dto.setAllowRelaxation(true);
        dto.setTimeBudgetMinutes(5);
        dto.setClientRequestId("success-flow");

        MatchTicketVO created = service.createMatchTicket(dto);

        assertEquals("PENDING_MATCH", created.getMatchStatus());
        assertEquals(1, created.getWaitStage());

        MatchTicketVO pending = service.getMatchTicket(created.getTicketId());
        assertEquals("PENDING_MATCH", pending.getMatchStatus());
        assertNull(pending.getCandidateRoomId());

        // Multi-player script requires minPollsForMatch=5 (15s simulated wait)
        // Poll 3 more times to reach CANDIDATE_READY
        MatchTicketVO candidateReady = service.getMatchTicket(created.getTicketId());
        candidateReady = service.getMatchTicket(created.getTicketId());
        candidateReady = service.getMatchTicket(created.getTicketId());
        candidateReady = service.getMatchTicket(created.getTicketId());
        assertEquals("CANDIDATE_READY", candidateReady.getMatchStatus());
        assertNotNull(candidateReady.getCurrentCandidateId());

        // One more poll to reach MATCHED
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        assertEquals("MATCHED", matched.getMatchStatus());
        assertNotNull(matched.getCandidateRoomId());

        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());
        assertEquals("PREPARING", openingContext.getRoomStatus());
        assertNotNull(openingContext.getAssignedRole());
        assertFalse(openingContext.getNpcSummaries().isEmpty());
        assertFalse(openingContext.getVisibleClues().isEmpty());
    }

    @Test
    void shouldCreateFreshRoomForNewRoundAfterPreviousMatchAlreadyStarted() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();

        MatchTicketCreateDTO firstRound = new MatchTicketCreateDTO();
        firstRound.setScriptId(1004L);
        firstRound.setAllowRelaxation(true);
        firstRound.setClientRequestId("fresh-room-round-1");

        MatchTicketVO firstTicket = service.createMatchTicket(firstRound);
        for (int i = 0; i < 6; i++) {
            service.getMatchTicket(firstTicket.getTicketId());
        }
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());

        MatchTicketCreateDTO secondRound = new MatchTicketCreateDTO();
        secondRound.setScriptId(1004L);
        secondRound.setAllowRelaxation(true);
        secondRound.setClientRequestId("fresh-room-round-2");

        MatchTicketVO secondTicket = service.createMatchTicket(secondRound);
        for (int i = 0; i < 6; i++) {
            service.getMatchTicket(secondTicket.getTicketId());
        }
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertNotNull(firstMatched.getCandidateRoomId());
        assertNotNull(secondMatched.getCandidateRoomId());
        assertNotEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());
    }

    @Test
    void shouldCreateFreshRoomAndFreshSessionForRealPlayersAcrossRounds() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        Long firstRoomId = completeTwoPlayerRound(service, 1004L, "real-round-a");
        Long secondRoomId = completeTwoPlayerRound(service, 1004L, "real-round-b");

        assertNotNull(firstRoomId);
        assertNotNull(secondRoomId);
        assertNotEquals(firstRoomId, secondRoomId);
    }

    @Test
    void shouldExposeDistinctPlayerSpeakerIdentityInTimeline() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        Long sessionId = completeTwoPlayerRoundWithSession(service, 1004L, "speaker-metadata").sessionId();

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        SessionActionCreateDTO firstAction = new SessionActionCreateDTO();
        firstAction.setActionType("SPEAK");
        firstAction.setContent("我先核对巡牌。");
        service.submitAction(sessionId, firstAction);

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        SessionActionCreateDTO secondAction = new SessionActionCreateDTO();
        secondAction.setActionType("SPEAK");
        secondAction.setContent("我补充账房口供。");
        service.submitAction(sessionId, secondAction);

        Page<SessionTimelineItemVO> timeline = service.pageTimeline(sessionId, new SessionTimelineQueryDTO());

        assertTrue(timeline.getRecords().stream().anyMatch(item ->
                "PLAYER_ACTION".equals(item.getEventType())
                        && Long.valueOf(101L).equals(item.getSpeakerUserId())
                        && "Jack".equals(item.getSpeakerDisplayName())
                        && item.getSpeakerRoleId() != null
                        && item.getSpeakerRoleName() != null
                        && !item.getSpeakerRoleName().isBlank()
                        && "https://example.com/jack.png".equals(item.getSpeakerAvatar())
                        && "我先核对巡牌。".equals(item.getEventSummary())
        ));
        assertTrue(timeline.getRecords().stream().anyMatch(item ->
                "PLAYER_ACTION".equals(item.getEventType())
                        && Long.valueOf(202L).equals(item.getSpeakerUserId())
                        && "Mask".equals(item.getSpeakerDisplayName())
                        && item.getSpeakerRoleId() != null
                        && item.getSpeakerRoleName() != null
                        && !item.getSpeakerRoleName().isBlank()
                        && "https://example.com/mask.png".equals(item.getSpeakerAvatar())
                        && "我补充账房口供。".equals(item.getEventSummary())
        ));
    }

    @Test
    void shouldRejectViewerOutsideRoomInsteadOfFallingBackToFirstSeat() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        RoundResult round = completeTwoPlayerRoundWithSession(service, 1004L, "reject-outsider");

        service.useUser(303L, "Other", "other", "https://example.com/other.png");

        assertThrows(BusinessException.class, () -> service.getSessionContext(round.sessionId()));

        SessionActionCreateDTO outsiderAction = new SessionActionCreateDTO();
        outsiderAction.setActionType("SPEAK");
        outsiderAction.setContent("我不应被写成房间第一席位。");
        outsiderAction.setClientRequestId("outsider-action");

        assertThrows(BusinessException.class, () -> service.submitAction(round.sessionId(), outsiderAction));
    }

    @Test
    void shouldReturnLatestTimelineWindowOnFirstPage() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        Long sessionId = completeTwoPlayerRoundWithSession(service, 1004L, "timeline-latest-window").sessionId();

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        for (int index = 1; index <= 4; index++) {
            SessionActionCreateDTO action = new SessionActionCreateDTO();
            action.setActionType(index == 4 ? "USE_CLUE" : "SPEAK");
            action.setContent("最新窗口验证动作-" + index + "，继续推进夜巡调查。");
            service.submitAction(sessionId, action);
        }

        SessionTimelineQueryDTO query = new SessionTimelineQueryDTO();
        query.setPageNum(1);
        query.setPageSize(10);

        Page<SessionTimelineItemVO> timeline = service.pageTimeline(sessionId, query);

        assertFalse(timeline.getRecords().isEmpty());
        assertTrue(timeline.getRecords().stream().anyMatch(item ->
                "PLAYER_ACTION".equals(item.getEventType())
                        && "最新窗口验证动作-4，继续推进夜巡调查。".equals(item.getEventSummary())
        ));
    }

    @Test
    void shouldReturnFailedMatchWithFallbackSuggestion() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1002L);
        dto.setExperienceLevel("MASTER");
        dto.setAllowRelaxation(false);
        dto.setTimeBudgetMinutes(1);
        dto.setClientRequestId("failed-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO failed = service.getMatchTicket(created.getTicketId());

        assertEquals("FAILED", failed.getMatchStatus());
        assertEquals(3, failed.getWaitStage());
        assertNotNull(failed.getFallbackSuggestion());
        assertTrue(failed.getFallbackSuggestion().contains("切换"));
        assertFalse(failed.getSuggestions().isEmpty());
    }

    @Test
    void shouldCancelQueuedMatchTicket() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("cancel-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        MatchTicketVO cancelled = service.cancelMatchTicket(created.getTicketId());

        assertEquals(created.getTicketId(), cancelled.getTicketId());
        assertEquals("CANCELLED", cancelled.getMatchStatus());
        assertNotNull(cancelled.getCancelledAt());
    }

    @Test
    void shouldExposeStructuredSessionContextAfterOpening() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("session-context-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());

        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());
        SessionContextVO context = service.getSessionContext(openingContext.getSessionId());

        assertEquals(openingContext.getRoomId(), context.getRoomId());
        assertEquals(openingContext.getScriptId(), context.getScriptId());
        assertEquals("PLAYING", context.getSessionStatus());
        assertNotNull(context.getCurrentStageId());
        assertNotNull(context.getCurrentStageName());
        assertNotNull(context.getSelfRole());
        assertFalse(context.getVisibleClues().isEmpty());
        assertFalse(context.getAllowedActions().isEmpty());
        assertFalse(context.getRecentEvents().isEmpty());
    }

    @Test
    void shouldExposeStageGuidanceInOpeningAndSessionContext() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("stage-guidance-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());

        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());
        SessionContextVO sessionContext = service.getSessionContext(openingContext.getSessionId());

        assertNotNull(openingContext.getStageGuidance());
        assertNotNull(openingContext.getStageGuidance().getObjective());
        assertFalse(openingContext.getStageGuidance().getObjective().isBlank());
        assertFalse(openingContext.getStageGuidance().getSuggestedActions().isEmpty());

        assertNotNull(sessionContext.getStageGuidance());
        assertNotNull(sessionContext.getStageGuidance().getNextStepHint());
        assertFalse(sessionContext.getStageGuidance().getNextStepHint().isBlank());
        assertFalse(sessionContext.getStageGuidance().getSuggestedTargets().isEmpty());
    }

    @Test
    void shouldRestoreSessionContextAndActiveSessionAfterServiceRestart() {
        InMemoryRuntimeStateStore runtimeStateStore = new InMemoryRuntimeStateStore();

        SwitchableUserPlayerService firstService = new SwitchableUserPlayerService(
                new RecordingInternalAiService(),
                runtimeStateStore
        );
        RoundResult round = completeTwoPlayerRoundWithSession(firstService, 1004L, "session-restore");

        firstService.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActionType("SPEAK");
        action.setContent("我先核对更夫的口供。");
        firstService.submitAction(round.sessionId(), action);

        PlayerActiveSessionVO activeBeforeRestart = firstService.getActiveSession();
        assertNotNull(activeBeforeRestart);
        assertEquals(round.sessionId(), activeBeforeRestart.getSessionId());
        assertEquals(round.roomId(), activeBeforeRestart.getRoomId());

        SwitchableUserPlayerService restartedService = new SwitchableUserPlayerService(
                new RecordingInternalAiService(),
                runtimeStateStore
        );
        restartedService.useUser(101L, "Jack", "jack", "https://example.com/jack.png");

        PlayerActiveSessionVO activeAfterRestart = restartedService.getActiveSession();
        assertNotNull(activeAfterRestart);
        assertEquals(round.sessionId(), activeAfterRestart.getSessionId());
        assertEquals(round.roomId(), activeAfterRestart.getRoomId());

        SessionContextVO restoredContext = restartedService.getSessionContext(round.sessionId());
        assertEquals(round.roomId(), restoredContext.getRoomId());
        assertNotNull(restoredContext.getStageGuidance());
        assertFalse(restoredContext.getRecentEvents().isEmpty());

        Page<SessionTimelineItemVO> timeline = restartedService.pageTimeline(round.sessionId(), new SessionTimelineQueryDTO());
        assertFalse(timeline.getRecords().isEmpty());
        assertTrue(timeline.getRecords().stream().anyMatch(item ->
                "PLAYER_ACTION".equals(item.getEventType())
                        && "我先核对更夫的口供。".equals(item.getEventSummary())
        ));

        restartedService.clearActiveSession();
        assertNull(restartedService.getActiveSession());
    }

    @Test
    void shouldKeepMainFlowAvailableWhenRuntimeStateStoreThrows() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService(
                new RecordingInternalAiService(),
                new ThrowingRuntimeStateStore()
        );

        RoundResult round = completeTwoPlayerRoundWithSession(service, 1004L, "runtime-store-guard");

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        PlayerActiveSessionVO activeSession = service.getActiveSession();
        assertNotNull(activeSession);
        assertEquals(round.sessionId(), activeSession.getSessionId());
        assertEquals(round.roomId(), activeSession.getRoomId());

        SessionContextVO sessionContext = service.getSessionContext(round.sessionId());
        assertEquals(round.roomId(), sessionContext.getRoomId());

        service.clearActiveSession();
        assertNull(service.getActiveSession());
    }

    @Test
    void shouldAssignDifferentRolesAndPrivateInfoToDifferentPlayersInSameRoom() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L);
        MatchTicketCreateDTO playerOneTicket = new MatchTicketCreateDTO();
        playerOneTicket.setScriptId(1004L);
        playerOneTicket.setAllowRelaxation(true);
        playerOneTicket.setClientRequestId("role-assignment-u1");
        MatchTicketVO firstTicket = service.createMatchTicket(playerOneTicket);
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L);
        MatchTicketCreateDTO playerTwoTicket = new MatchTicketCreateDTO();
        playerTwoTicket.setScriptId(1004L);
        playerTwoTicket.setAllowRelaxation(true);
        playerTwoTicket.setClientRequestId("role-assignment-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(playerTwoTicket);
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(101L);
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L);
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());

        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());

        service.useUser(101L);
        OpeningContextVO firstOpening = service.getOpeningContext(firstMatched.getCandidateRoomId());
        SessionContextVO firstSession = service.getSessionContext(firstOpening.getSessionId());

        service.useUser(202L);
        OpeningContextVO secondOpening = service.getOpeningContext(secondMatched.getCandidateRoomId());
        SessionContextVO secondSession = service.getSessionContext(secondOpening.getSessionId());

        assertNotEquals(firstOpening.getAssignedRole().getRoleId(), secondOpening.getAssignedRole().getRoleId());
        assertNotEquals(firstOpening.getAssignedRole().getRoleName(), secondOpening.getAssignedRole().getRoleName());
        assertFalse(firstOpening.getAssignedRole().getPrivateSetting().isBlank());
        assertFalse(secondOpening.getAssignedRole().getPrivateSetting().isBlank());
        assertNotEquals(firstSession.getSelfRole().getRoleName(), secondSession.getSelfRole().getRoleName());
        assertNotEquals(firstSession.getSelfRole().getPrivateSetting(), secondSession.getSelfRole().getPrivateSetting());
    }

    @Test
    void shouldExposeRoleCampInOpeningAndSessionContext() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("camp-context-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());

        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());
        SessionContextVO sessionContext = service.getSessionContext(openingContext.getSessionId());

        assertNotNull(openingContext.getAssignedRole().getCamp());
        assertNotNull(sessionContext.getSelfRole().getCamp());
        assertEquals(openingContext.getAssignedRole().getCamp(), sessionContext.getSelfRole().getCamp());
    }

    @Test
    void shouldMatchTwoPlayerScriptWithoutLongPollingDelay() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L);
        MatchTicketCreateDTO firstTicketDto = new MatchTicketCreateDTO();
        firstTicketDto.setScriptId(1004L);
        firstTicketDto.setAllowRelaxation(true);
        firstTicketDto.setClientRequestId("fast-two-player-u1");
        MatchTicketVO firstTicket = service.createMatchTicket(firstTicketDto);
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L);
        MatchTicketCreateDTO secondTicketDto = new MatchTicketCreateDTO();
        secondTicketDto.setScriptId(1004L);
        secondTicketDto.setAllowRelaxation(true);
        secondTicketDto.setClientRequestId("fast-two-player-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(secondTicketDto);
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(101L);
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());
        service.useUser(202L);
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertNotNull(firstMatched.getCandidateRoomId());
        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());
    }

    @Test
    void shouldKeepFirstTwoPlayerTicketQueuedUntilAnotherPlayerJoinsSameScriptQueue() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L);
        MatchTicketCreateDTO firstTicketDto = new MatchTicketCreateDTO();
        firstTicketDto.setScriptId(1004L);
        firstTicketDto.setAllowRelaxation(true);
        firstTicketDto.setClientRequestId("queue-hold-u1");
        MatchTicketVO firstTicket = service.createMatchTicket(firstTicketDto);

        MatchTicketVO firstPoll = service.getMatchTicket(firstTicket.getTicketId());
        MatchTicketVO fifthPoll = null;
        for (int i = 0; i < 4; i++) {
            fifthPoll = service.getMatchTicket(firstTicket.getTicketId());
        }

        assertEquals("PENDING_MATCH", firstPoll.getMatchStatus());
        assertNotNull(fifthPoll);
        assertEquals("PENDING_MATCH", fifthPoll.getMatchStatus());
        assertEquals(2, fifthPoll.getRequiredPlayerCount());
        assertEquals(1, fifthPoll.getCurrentPlayerCount());
        assertNull(fifthPoll.getCandidateRoomId());

        service.useUser(202L);
        MatchTicketCreateDTO secondTicketDto = new MatchTicketCreateDTO();
        secondTicketDto.setScriptId(1004L);
        secondTicketDto.setAllowRelaxation(true);
        secondTicketDto.setClientRequestId("queue-hold-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(secondTicketDto);
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(101L);
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());
        service.useUser(202L);
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());
        assertEquals(firstMatched.getCandidateSessionId(), secondMatched.getCandidateSessionId());
        assertNotNull(firstMatched.getCandidateSessionId());
    }

    @Test
    void shouldReuseExistingActiveTicketWhenSameUserStartsSameMatchTwice() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketCreateDTO firstTicketDto = new MatchTicketCreateDTO();
        firstTicketDto.setScriptId(1004L);
        firstTicketDto.setAllowRelaxation(true);
        firstTicketDto.setClientRequestId("duplicate-queue-u1-a");
        MatchTicketVO firstTicket = service.createMatchTicket(firstTicketDto);
        service.getMatchTicket(firstTicket.getTicketId());

        MatchTicketCreateDTO duplicateTicketDto = new MatchTicketCreateDTO();
        duplicateTicketDto.setScriptId(1004L);
        duplicateTicketDto.setAllowRelaxation(true);
        duplicateTicketDto.setClientRequestId("duplicate-queue-u1-b");
        MatchTicketVO duplicateAttempt = service.createMatchTicket(duplicateTicketDto);
        MatchTicketVO duplicatePolled = service.getMatchTicket(duplicateAttempt.getTicketId());

        assertEquals(firstTicket.getTicketId(), duplicateAttempt.getTicketId());
        assertEquals(firstTicket.getTicketId(), duplicatePolled.getTicketId());

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketCreateDTO secondTicketDto = new MatchTicketCreateDTO();
        secondTicketDto.setScriptId(1004L);
        secondTicketDto.setAllowRelaxation(true);
        secondTicketDto.setClientRequestId("duplicate-queue-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(secondTicketDto);
        MatchTicketVO secondPoll = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals(2, secondPoll.getCurrentPlayerCount());

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());
        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertEquals(2, firstMatched.getCurrentPlayerCount());
        assertEquals(2, secondMatched.getCurrentPlayerCount());
        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        OpeningContextVO openingContext = service.getOpeningContext(firstMatched.getCandidateRoomId());
        assertEquals(2, openingContext.getRoleNames().size());
    }

    @Test
    void shouldKeepThirdTwoPlayerTicketInNextQueueInsteadOfShowingThreeOfTwo() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketCreateDTO firstTicketDto = new MatchTicketCreateDTO();
        firstTicketDto.setScriptId(1004L);
        firstTicketDto.setAllowRelaxation(true);
        firstTicketDto.setClientRequestId("over-capacity-u1");
        MatchTicketVO firstTicket = service.createMatchTicket(firstTicketDto);
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketCreateDTO secondTicketDto = new MatchTicketCreateDTO();
        secondTicketDto.setScriptId(1004L);
        secondTicketDto.setAllowRelaxation(true);
        secondTicketDto.setClientRequestId("over-capacity-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(secondTicketDto);
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(303L, "Nova", "nova", "https://example.com/nova.png");
        MatchTicketCreateDTO thirdTicketDto = new MatchTicketCreateDTO();
        thirdTicketDto.setScriptId(1004L);
        thirdTicketDto.setAllowRelaxation(true);
        thirdTicketDto.setClientRequestId("over-capacity-u3");
        MatchTicketVO thirdTicket = service.createMatchTicket(thirdTicketDto);
        MatchTicketVO thirdPoll = service.getMatchTicket(thirdTicket.getTicketId());

        assertEquals("PENDING_MATCH", thirdPoll.getMatchStatus());
        assertEquals(2, thirdPoll.getRequiredPlayerCount());
        assertEquals(1, thirdPoll.getCurrentPlayerCount());
        assertNull(thirdPoll.getCandidateRoomId());

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());
        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertEquals(2, firstMatched.getCurrentPlayerCount());
        assertEquals(2, secondMatched.getCurrentPlayerCount());
        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());
    }

    @Test
    void shouldMatchPlayersByScriptQueueIgnoringInterestTagsAndGamePreference() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService();

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketVO firstTicket = service.createMatchTicket(matchTicket(
                1001L,
                "tag-match-u1",
                List.of("汉服爱好者", "古典文学迷", "推理型"),
                "推理型"
        ));
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketVO secondTicket = service.createMatchTicket(matchTicket(
                1001L,
                "tag-match-u2",
                List.of("汉服爱好者", "古典文学迷", "推理型"),
                "推理型"
        ));
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(505L, "Echo", "echo", "https://example.com/echo.png");
        MatchTicketVO thirdTicket = service.createMatchTicket(matchTicket(
                1001L,
                "tag-match-u3",
                List.of("汉服爱好者", "情感型"),
                "情感型"
        ));
        service.getMatchTicket(thirdTicket.getTicketId());

        service.useUser(303L, "Nova", "nova", "https://example.com/nova.png");
        MatchTicketVO fourthTicket = service.createMatchTicket(matchTicket(
                1001L,
                "tag-match-u4",
                List.of("汉服爱好者", "古典文学迷", "推理型"),
                "推理型"
        ));
        service.getMatchTicket(fourthTicket.getTicketId());

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        for (int i = 0; i < 5; i++) {
            service.getMatchTicket(firstTicket.getTicketId());
        }

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketVO firstMatched = service.getMatchTicket(firstTicket.getTicketId());
        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());
        service.useUser(505L, "Echo", "echo", "https://example.com/echo.png");
        MatchTicketVO thirdMatched = service.getMatchTicket(thirdTicket.getTicketId());
        service.useUser(303L, "Nova", "nova", "https://example.com/nova.png");
        MatchTicketVO fourthMatched = service.getMatchTicket(fourthTicket.getTicketId());

        assertEquals("MATCHED", firstMatched.getMatchStatus());
        assertEquals("MATCHED", secondMatched.getMatchStatus());
        assertEquals("MATCHED", thirdMatched.getMatchStatus());
        assertEquals("MATCHED", fourthMatched.getMatchStatus());
        assertEquals(firstMatched.getCandidateRoomId(), secondMatched.getCandidateRoomId());
        assertEquals(firstMatched.getCandidateRoomId(), thirdMatched.getCandidateRoomId());
        assertEquals(firstMatched.getCandidateRoomId(), fourthMatched.getCandidateRoomId());
        assertTrue(firstMatched.getEstimatedWaitSeconds() <= 180);
    }

    @Test
    void shouldWriteKeyMemoryAndAdvancePlotAfterNpcInteraction() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(new RecordingInternalAiService());
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("npc-action-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActorId(2001L);
        action.setActionType("SPEAK");
        action.setContent("我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。");
        action.setTargetRoleId(3001L);
        action.setClientRequestId("action-9001");

        NpcResponseVO response = service.submitAction(openingContext.getSessionId(), action);

        assertTrue(response.getAccepted());
        assertEquals("TEXT", response.getResponseMode());
        assertFalse(response.getNpcReplies().isEmpty());
        assertNotNull(response.getSessionVersion());
        assertNotNull(response.getStageTransition());
        assertEquals("stage-investigation", response.getStageTransition().getToStageId());
        assertFalse(response.getClueUpdates().isEmpty());
        assertFalse(response.getMemoryWrites().isEmpty());

        SessionContextVO updatedContext = service.getSessionContext(openingContext.getSessionId());
        assertEquals("stage-investigation", updatedContext.getCurrentStageId());
        assertEquals("调查追问", updatedContext.getCurrentStageName());
        assertEquals(response.getSessionVersion(), updatedContext.getSessionVersion());
        assertTrue(updatedContext.getVisibleClues().stream()
                .anyMatch(clue -> "ledger-corner".equals(clue.getClueId())));
        assertTrue(updatedContext.getRecentEvents().stream()
                .anyMatch(event -> event.getSummary().contains("关键记忆")));

        SessionTimelineQueryDTO query = new SessionTimelineQueryDTO();
        Page<SessionTimelineItemVO> timeline = service.pageTimeline(openingContext.getSessionId(), query);
        assertTrue(timeline.getRecords().stream()
                .anyMatch(item -> "MEMORY_WRITE".equals(item.getEventType())));
        assertTrue(timeline.getRecords().stream()
                .anyMatch(item -> item.getEventSummary().contains("血迹木牌")));
    }

    @Test
    void shouldAdvanceFromInvestigationToConfrontationAfterKeyEvidenceIsRaised() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(new RecordingInternalAiService());
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("confrontation-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO firstAction = new SessionActionCreateDTO();
        firstAction.setActorId(openingContext.getAssignedRole().getRoleId());
        firstAction.setActionType("SPEAK");
        firstAction.setContent("我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。");
        firstAction.setTargetRoleId(3001L);
        firstAction.setClientRequestId("confrontation-step-1");
        service.submitAction(openingContext.getSessionId(), firstAction);

        SessionActionCreateDTO secondAction = new SessionActionCreateDTO();
        secondAction.setActorId(openingContext.getAssignedRole().getRoleId());
        secondAction.setActionType("USE_CLUE");
        secondAction.setContent("我出示值夜册残页和沾血账角，要求众人到祠堂当面对质。");
        secondAction.setTargetRoleId(3003L);
        secondAction.setExpectedStageId("stage-investigation");
        secondAction.setClientRequestId("confrontation-step-2");

        NpcResponseVO response = service.submitAction(openingContext.getSessionId(), secondAction);

        assertNotNull(response.getStageTransition());
        assertEquals("stage-investigation", response.getStageTransition().getFromStageId());
        assertEquals("stage-confrontation", response.getStageTransition().getToStageId());
        assertEquals("祠堂对质", response.getStageTransition().getToStageName());

        SessionContextVO updatedContext = service.getSessionContext(openingContext.getSessionId());
        assertEquals("stage-confrontation", updatedContext.getCurrentStageId());
        assertEquals("祠堂对质", updatedContext.getCurrentStageName());

        SessionTimelineQueryDTO query = new SessionTimelineQueryDTO();
        Page<SessionTimelineItemVO> timeline = service.pageTimeline(openingContext.getSessionId(), query);
        assertTrue(timeline.getRecords().stream()
                .anyMatch(item -> "STAGE_TRANSITION".equals(item.getEventType())
                        && item.getEventSummary().contains("stage-confrontation")));
    }

    @Test
    void shouldFinishSessionAndHideActiveEntryWhenSettlementReady() {
        SwitchableUserPlayerService service = new SwitchableUserPlayerService(new RecordingInternalAiService(), LarpRuntimeStateStore.noop());
        RoundResult round = completeTwoPlayerRoundWithSession(service, 1004L, "finished-active-session");

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        OpeningContextVO openingContext = service.getOpeningContext(round.roomId());

        SessionActionCreateDTO firstAction = new SessionActionCreateDTO();
        firstAction.setActorId(openingContext.getAssignedRole().getRoleId());
        firstAction.setActionType("SPEAK");
        firstAction.setContent("我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。");
        firstAction.setTargetRoleId(3001L);
        firstAction.setClientRequestId("finished-active-session-step-1");
        service.submitAction(round.sessionId(), firstAction);

        SessionActionCreateDTO endingAction = new SessionActionCreateDTO();
        endingAction.setActorId(openingContext.getAssignedRole().getRoleId());
        endingAction.setActionType("USE_CLUE");
        endingAction.setContent("我出示值夜册残页和沾血账角，要求众人到祠堂当面对质。");
        endingAction.setTargetRoleId(3003L);
        endingAction.setExpectedStageId("stage-investigation");
        endingAction.setClientRequestId("finished-active-session-step-2");

        NpcResponseVO response = service.submitAction(round.sessionId(), endingAction);

        assertTrue(Boolean.TRUE.equals(response.getSettlementReady()));
        SessionContextVO finishedContext = service.getSessionContext(round.sessionId());
        assertEquals("FINISHED", finishedContext.getSessionStatus());
        assertNull(service.getActiveSession());

        SessionActionCreateDTO blockedAction = new SessionActionCreateDTO();
        blockedAction.setActorId(openingContext.getAssignedRole().getRoleId());
        blockedAction.setActionType("SPEAK");
        blockedAction.setContent("结算后不应继续推进剧情。");

        assertThrows(BusinessException.class, () -> service.submitAction(round.sessionId(), blockedAction));
    }

    @Test
    void shouldExposeStructuredSettlementAfterConfrontation() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("settlement-structured-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO firstAction = new SessionActionCreateDTO();
        firstAction.setActorId(openingContext.getAssignedRole().getRoleId());
        firstAction.setActionType("SPEAK");
        firstAction.setContent("我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。");
        firstAction.setTargetRoleId(3001L);
        firstAction.setClientRequestId("settlement-step-1");
        service.submitAction(openingContext.getSessionId(), firstAction);

        SessionActionCreateDTO secondAction = new SessionActionCreateDTO();
        secondAction.setActorId(openingContext.getAssignedRole().getRoleId());
        secondAction.setActionType("USE_CLUE");
        secondAction.setContent("我出示值夜册残页和沾血账角，要求众人到祠堂当面对质。");
        secondAction.setTargetRoleId(3003L);
        secondAction.setExpectedStageId("stage-investigation");
        secondAction.setClientRequestId("settlement-step-2");
        service.submitAction(openingContext.getSessionId(), secondAction);

        SessionSettlementVO settlement = service.getSettlement(openingContext.getSessionId());

        assertEquals("真相成立", settlement.getEndingType());
        assertNotNull(settlement.getCampResult());
        assertEquals(2, settlement.getCampResult().size());
        assertTrue(settlement.getCampResult().stream()
                .anyMatch(item -> "查明真相阵营".equals(item.getCampName()) && "胜利".equals(item.getResult())));
        assertTrue(settlement.getCampResult().stream()
                .anyMatch(item -> "灭证保身阵营".equals(item.getCampName()) && "失败".equals(item.getResult())));

        assertNotNull(settlement.getRoleOutcome());
        assertEquals(4, settlement.getRoleOutcome().size());
        assertTrue(settlement.getRoleOutcome().stream()
                .anyMatch(item -> "谢清词".equals(item.getRoleName()) && "未达成".equals(item.getResult())));

        assertNotNull(settlement.getPlayerFeedback());
        assertFalse(settlement.getPlayerFeedback().getDimensions().isEmpty());
        assertTrue(settlement.getPlayerFeedback().getDimensions().stream()
                .anyMatch(item -> "沉浸感".equals(item.getLabel())));
    }

    @Test
    void shouldExposeLampContractDedicatedSettlementResults() throws Exception {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        Object roomRuntime = roomRuntime(7014L, 8014L, 14L, List.of(
                roleProfile(service, "role-shen-yan", "沈砚"),
                roleProfile(service, "role-lu-qingci", "陆青瓷"),
                roleProfile(service, "role-han-zhiwei", "韩知微")
        ));

        Method buildSessionSettlement = LarpPlayerServiceImpl.class.getDeclaredMethod(
                "buildSessionSettlement",
                nestedClass("RoomRuntime")
        );
        buildSessionSettlement.setAccessible(true);

        SessionSettlementVO settlement = (SessionSettlementVO) buildSessionSettlement.invoke(service, roomRuntime);

        assertEquals("真相成立", settlement.getEndingType());
        assertTrue(settlement.getResultSummary().contains("陆青瓷藏契灭证"));
        assertEquals(2, settlement.getCampResult().size());
        assertTrue(settlement.getCampResult().stream()
                .anyMatch(item -> "查明真相阵营".equals(item.getCampName()) && "胜利".equals(item.getResult())));
        assertTrue(settlement.getCampResult().stream()
                .anyMatch(item -> "灭证保身阵营".equals(item.getCampName()) && "失败".equals(item.getResult())));

        assertEquals(3, settlement.getRoleOutcome().size());
        assertTrue(settlement.getRoleOutcome().stream()
                .anyMatch(item -> "沈砚".equals(item.getRoleName())
                        && "查明真相阵营".equals(item.getCamp())
                        && "达成".equals(item.getResult())));
        assertTrue(settlement.getRoleOutcome().stream()
                .anyMatch(item -> "陆青瓷".equals(item.getRoleName())
                        && "灭证保身阵营".equals(item.getCamp())
                        && "未达成".equals(item.getResult())));
        assertTrue(settlement.getRoleOutcome().stream()
                .anyMatch(item -> "韩知微".equals(item.getRoleName())
                        && "查明真相阵营".equals(item.getCamp())
                        && "达成".equals(item.getResult())));
    }

    @Test
    void shouldBuildStructuredNpcContextAndTaggedMemoryRequest() {
        RecordingInternalAiService aiService = new RecordingInternalAiService();
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("structured-context-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId()); // pollCount=6 -> MATCHED
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActorId(2001L);
        action.setActionType("SPEAK");
        action.setContent("我想继续追问夜巡木牌上的血迹和账房门角。");
        action.setTargetRoleId(3001L);
        action.setExpectedStageId("stage-opening");
        action.setClientRequestId("structured-action-1");

        service.submitAction(openingContext.getSessionId(), action);

        assertNotNull(aiService.lastNpcRequest);
        assertEquals(1001L, aiService.lastNpcRequest.getScriptId());
        assertEquals(10010L, aiService.lastNpcRequest.getScriptVersionId());
        assertEquals(3001L, aiService.lastNpcRequest.getNpcRoleId());
        assertEquals("我想继续追问夜巡木牌上的血迹和账房门角。",
                aiService.lastNpcRequest.getPlayerAction().get("content"));
        assertEquals("CLUE_QUERY", aiService.lastNpcRequest.getRetrievalPolicy().get("mode"));
        assertEquals("TEXT", aiService.lastNpcRequest.getOutputConstraint().get("responseMode"));
        assertEquals("qwen", aiService.lastNpcRequest.getOutputConstraint().get("provider"));
        assertEquals("stage-opening", aiService.lastNpcRequest.getHardState().get("currentStageId"));
        assertTrue(aiService.lastNpcRequest.getHardState().get("selfRoleProfile") instanceof Map<?, ?>);
        assertTrue(aiService.lastNpcRequest.getHardState().get("targetNpcProfile") instanceof Map<?, ?>);
        Map<?, ?> selfRoleProfile = (Map<?, ?>) aiService.lastNpcRequest.getHardState().get("selfRoleProfile");
        Map<?, ?> targetNpcProfile = (Map<?, ?>) aiService.lastNpcRequest.getHardState().get("targetNpcProfile");
        assertEquals(2001L, selfRoleProfile.get("roleId"));
        assertEquals("裴砚书", selfRoleProfile.get("roleName"));
        assertEquals("说话克制、先陈证据后下结论。", selfRoleProfile.get("speakingStyle"));
        assertEquals(3001L, targetNpcProfile.get("roleId"));
        assertEquals("更夫", targetNpcProfile.get("roleName"));
        assertEquals("负责报更和夜巡交接，掌握第一手口供。", targetNpcProfile.get("publicSetting"));
        assertEquals("谨慎、碎片化作答，只在证据被点中时透露关键信息。", targetNpcProfile.get("speakingStyle"));
        assertFalse(aiService.lastNpcRequest.getRecentContext().isEmpty());
        assertTrue(aiService.lastNpcRequest.getRecentContext().stream()
                .allMatch(item -> item.containsKey("summary")));
        assertTrue(((List<?>) aiService.lastNpcRequest.getHardState().get("visibleClues")).stream()
                .allMatch(item -> item instanceof Map<?, ?>));

        assertNotNull(aiService.lastConsistencyRequest);
        assertEquals("PRE_RETURN", aiService.lastConsistencyRequest.getCheckMode());
        assertEquals("stage-opening", aiService.lastConsistencyRequest.getHardState().get("currentStageId"));
        assertFalse(aiService.lastConsistencyRequest.getVisibleClues().isEmpty());

        assertNotNull(aiService.lastMemoryRequest);
        assertEquals("CLUE_MEMORY", aiService.lastMemoryRequest.getMemoryType());
        assertNotNull(aiService.lastMemoryRequest.getSourceEventId());
        assertEquals("血迹木牌与账房门角形成新的关联。",
                aiService.lastMemoryRequest.getSummaryText());
        assertNotNull(aiService.lastMemoryRequest.getImportance());
        assertTrue(aiService.lastMemoryRequest.getImportance() > 0);
        assertTrue(aiService.lastMemoryRequest.getTags().contains("stage:stage-investigation"));
        assertTrue(aiService.lastMemoryRequest.getTags().contains("room:" + openingContext.getRoomId()));
    }

    @Test
    void shouldSelectNpcBySceneRelevanceWhenTargetRoleIsNotExplicit() {
        RecordingInternalAiService aiService = new RecordingInternalAiService();
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("npc-relevance-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActorId(2001L);
        action.setActionType("INSPECT");
        action.setContent("我想查账房钥匙和账册登记，到底是谁动过。");
        action.setExpectedStageId("stage-opening");
        action.setClientRequestId("npc-relevance-action");

        service.submitAction(openingContext.getSessionId(), action);

        assertNotNull(aiService.lastNpcRequest);
        assertEquals(3003L, aiService.lastNpcRequest.getNpcRoleId());
        assertTrue(aiService.lastNpcRequest.getHardState().get("targetNpcProfile") instanceof Map<?, ?>);
        Map<?, ?> targetNpcProfile = (Map<?, ?>) aiService.lastNpcRequest.getHardState().get("targetNpcProfile");
        assertEquals("账房老仆", targetNpcProfile.get("roleName"));
    }

    @Test
    void shouldNotTriggerNpcReplyForPlainSpeechWithoutTargetOrInvestigationIntent() {
        RecordingInternalAiService aiService = new RecordingInternalAiService();
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl(aiService);

        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("plain-speech-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        service.getMatchTicket(created.getTicketId());
        MatchTicketVO matched = service.getMatchTicket(created.getTicketId());
        OpeningContextVO openingContext = service.getOpeningContext(matched.getCandidateRoomId());

        SessionActionCreateDTO action = new SessionActionCreateDTO();
        action.setActorId(2001L);
        action.setActionType("SPEAK");
        action.setContent("我先把自己的想法讲完，大家稍后再补充。");
        action.setExpectedStageId("stage-opening");
        action.setClientRequestId("plain-speech-action");

        NpcResponseVO response = service.submitAction(openingContext.getSessionId(), action);

        assertNull(aiService.lastNpcRequest);
        assertEquals("", response.getReplyText());
        assertTrue(response.getNpcReplies().isEmpty());
    }

    private static SessionContextVO.VisibleClue visibleClue(String clueId, String title, String status) {
        SessionContextVO.VisibleClue clue = new SessionContextVO.VisibleClue();
        clue.setClueId(clueId);
        clue.setTitle(title);
        clue.setStatus(status);
        return clue;
    }

    private static Object roleProfile(LarpPlayerServiceImpl service, String roleCode, String roleName) throws Exception {
        LarpScriptRole source = new LarpScriptRole();
        source.setRoleCode(roleCode);
        source.setRoleName(roleName);
        source.setRoleType("PLAYER");
        Method toRoleProfile = LarpPlayerServiceImpl.class.getDeclaredMethod("toRoleProfile", LarpScriptRole.class);
        toRoleProfile.setAccessible(true);
        return toRoleProfile.invoke(service, source);
    }

    private static Object roomRuntime(long roomId, long sessionId, long scriptId, List<?> playerRoles) throws Exception {
        Constructor<?> constructor = nestedClass("RoomRuntime").getDeclaredConstructor(
                long.class,
                long.class,
                long.class,
                Long.class,
                String.class,
                String.class,
                String.class,
                String.class,
                String.class,
                List.class,
                List.class,
                List.class,
                List.class,
                List.class,
                nestedClass("PlotRuntime")
        );
        constructor.setAccessible(true);
        return constructor.newInstance(
                roomId,
                sessionId,
                scriptId,
                null,
                "ACTIVE",
                "RUNNING",
                "灯影旧契",
                "stage-confrontation",
                "祠灯对质",
                playerRoles,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }

    private static Class<?> nestedClass(String simpleName) {
        for (Class<?> nestedClass : LarpPlayerServiceImpl.class.getDeclaredClasses()) {
            if (simpleName.equals(nestedClass.getSimpleName())) {
                return nestedClass;
            }
        }
        throw new IllegalArgumentException("Nested class not found: " + simpleName);
    }

    private static final class RecordingInternalAiService implements LarpInternalAiService {

        private NpcRespondRequestDTO lastNpcRequest;
        private MemoryUpsertRequestDTO lastMemoryRequest;
        private ConsistencyCheckRequestDTO lastConsistencyRequest;

        @Override
        public AiAssistTaskVO creatorAssist(CreatorAiAssistRequestDTO dto) {
            return null;
        }

        @Override
        public NpcResponseVO npcRespond(NpcRespondRequestDTO dto) {
            this.lastNpcRequest = dto;

            NpcResponseVO.NpcReply npcReply = new NpcResponseVO.NpcReply();
            npcReply.setNpcRoleId(dto.getNpcRoleId());
            npcReply.setRoleName("更夫");
            npcReply.setReplyText("昨夜三更后，账房门角确有血迹木牌坠落。");

            NpcResponseVO.MemoryWrite memoryWrite = new NpcResponseVO.MemoryWrite();
            memoryWrite.setMemoryType("CLUE_MEMORY");
            memoryWrite.setSummary("血迹木牌与账房门角形成新的关联。");

            NpcResponseVO.SceneAction sceneAction = new NpcResponseVO.SceneAction();
            sceneAction.setActionType("ADVANCE_PLOT");
            sceneAction.setActionLabel("更夫示意玩家转向账房门角继续调查。");

            NpcResponseVO response = new NpcResponseVO();
            response.setAccepted(Boolean.TRUE);
            response.setRequestId("recording-ai-request");
            response.setResponseMode("TEXT");
            response.setReplyText("昨夜三更后，账房门角确有血迹木牌坠落。");
            response.setNextNodeId(2L);
            response.setNpcReplies(List.of(npcReply));
            response.setSceneAction(sceneAction);
            response.setMemoryWrites(List.of(memoryWrite));
            response.setSettlementReady(Boolean.FALSE);
            return response;
        }

        @Override
        public boolean upsertMemory(MemoryUpsertRequestDTO dto) {
            this.lastMemoryRequest = dto;
            return true;
        }

        @Override
        public ConsistencyCheckVO checkConsistency(ConsistencyCheckRequestDTO dto) {
            this.lastConsistencyRequest = dto;
            ConsistencyCheckVO vo = new ConsistencyCheckVO();
            vo.setPassed(Boolean.TRUE);
            vo.setRiskFlag("NONE");
            vo.setWarnings(List.of());
            vo.setIssues(List.of());
            return vo;
        }
    }

    private static final class SwitchableUserPlayerService extends LarpPlayerServiceImpl {

        private Long userId;
        private String userAvatar;
        private String userDisplayName;
        private String userNickname;

        private SwitchableUserPlayerService() {
            super();
        }

        private SwitchableUserPlayerService(
                LarpInternalAiService larpInternalAiService,
                LarpRuntimeStateStore runtimeStateStore
        ) {
            super(larpInternalAiService);
            setRuntimeStateStore(runtimeStateStore);
        }

        void useUser(Long nextUserId) {
            useUser(nextUserId, "用户" + nextUserId, "角色" + nextUserId, "");
        }

        void useUser(Long nextUserId, String displayName, String nickname, String avatar) {
            this.userId = nextUserId;
            this.userDisplayName = displayName;
            this.userNickname = nickname;
            this.userAvatar = avatar;
        }

        @Override
        protected Long currentUserId() {
            return userId;
        }

        @Override
        protected com.glowxq.common.core.common.entity.BaseUserInfo currentUserInfo() {
            com.glowxq.common.core.common.entity.BaseUserInfo userInfo =
                    new com.glowxq.common.core.common.entity.BaseUserInfo();
            userInfo.setId(userId);
            userInfo.setName(userDisplayName);
            userInfo.setNickname(userNickname);
            userInfo.setAvatar(userAvatar);
            userInfo.setUsername("user_" + userId);
            return userInfo;
        }
    }

    private static Long completeTwoPlayerRound(SwitchableUserPlayerService service, Long scriptId, String requestPrefix) {
        return completeTwoPlayerRoundWithSession(service, scriptId, requestPrefix).roomId();
    }

    private static MatchTicketCreateDTO matchTicket(
            Long scriptId,
            String clientRequestId,
            List<String> tags,
            String teamMode
    ) {
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(scriptId);
        dto.setAllowRelaxation(true);
        dto.setInterestTags(tags.stream()
                .filter(tag -> tag.endsWith("爱好者") || tag.endsWith("文学迷"))
                .toList());
        dto.setGamePreferences(tags.stream()
                .filter(tag -> tag.endsWith("型"))
                .toList());
        dto.setPreferredRoleTags(tags);
        dto.setTeamMode(teamMode);
        dto.setMaxWaitSeconds(180);
        dto.setClientRequestId(clientRequestId);
        return dto;
    }

    private static RoundResult completeTwoPlayerRoundWithSession(
            SwitchableUserPlayerService service,
            Long scriptId,
            String requestPrefix
    ) {
        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        MatchTicketCreateDTO firstTicketDto = new MatchTicketCreateDTO();
        firstTicketDto.setScriptId(scriptId);
        firstTicketDto.setAllowRelaxation(true);
        firstTicketDto.setClientRequestId(requestPrefix + "-u1");
        MatchTicketVO firstTicket = service.createMatchTicket(firstTicketDto);
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketCreateDTO secondTicketDto = new MatchTicketCreateDTO();
        secondTicketDto.setScriptId(scriptId);
        secondTicketDto.setAllowRelaxation(true);
        secondTicketDto.setClientRequestId(requestPrefix + "-u2");
        MatchTicketVO secondTicket = service.createMatchTicket(secondTicketDto);
        service.getMatchTicket(secondTicket.getTicketId());

        service.useUser(101L, "Jack", "jack", "https://example.com/jack.png");
        service.getMatchTicket(firstTicket.getTicketId());

        service.useUser(202L, "Mask", "mask", "https://example.com/mask.png");
        MatchTicketVO secondMatched = service.getMatchTicket(secondTicket.getTicketId());
        return new RoundResult(secondMatched.getCandidateRoomId(), secondMatched.getCandidateSessionId());
    }

    private record RoundResult(Long roomId, Long sessionId) {
    }

    private static final class InMemoryRuntimeStateStore implements LarpRuntimeStateStore {
        private final Map<Long, LarpSessionRuntimeSnapshot> snapshotsBySessionId = new ConcurrentHashMap<>();
        private final Map<Long, Long> roomToSessionIndex = new ConcurrentHashMap<>();
        private final Map<Long, PlayerActiveSessionVO> activeSessionsByUserId = new ConcurrentHashMap<>();

        @Override
        public void saveSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
            snapshotsBySessionId.put(snapshot.getSessionId(), snapshot);
            roomToSessionIndex.put(snapshot.getRoomId(), snapshot.getSessionId());
        }

        @Override
        public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshot(Long sessionId) {
            return Optional.ofNullable(snapshotsBySessionId.get(sessionId));
        }

        @Override
        public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshotByRoomId(Long roomId) {
            Long sessionId = roomToSessionIndex.get(roomId);
            return sessionId == null ? Optional.empty() : findSessionSnapshot(sessionId);
        }

        @Override
        public void saveActiveSession(Long userId, PlayerActiveSessionVO session) {
            activeSessionsByUserId.put(userId, session);
        }

        @Override
        public Optional<PlayerActiveSessionVO> findActiveSession(Long userId) {
            return Optional.ofNullable(activeSessionsByUserId.get(userId));
        }

        @Override
        public void clearActiveSession(Long userId) {
            activeSessionsByUserId.remove(userId);
        }
    }

    private static final class ThrowingRuntimeStateStore implements LarpRuntimeStateStore {

        @Override
        public void saveSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
            throw new IllegalStateException("runtime store unavailable");
        }

        @Override
        public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshot(Long sessionId) {
            throw new IllegalStateException("runtime store unavailable");
        }

        @Override
        public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshotByRoomId(Long roomId) {
            throw new IllegalStateException("runtime store unavailable");
        }

        @Override
        public void saveActiveSession(Long userId, PlayerActiveSessionVO session) {
            throw new IllegalStateException("runtime store unavailable");
        }

        @Override
        public Optional<PlayerActiveSessionVO> findActiveSession(Long userId) {
            throw new IllegalStateException("runtime store unavailable");
        }

        @Override
        public void clearActiveSession(Long userId) {
            throw new IllegalStateException("runtime store unavailable");
        }
    }
}
