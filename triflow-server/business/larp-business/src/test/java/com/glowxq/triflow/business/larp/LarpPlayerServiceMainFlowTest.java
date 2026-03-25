package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionTimelineQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.glowxq.triflow.business.larp.service.impl.LarpPlayerServiceImpl;
import com.mybatisflex.core.paginate.Page;
import org.junit.jupiter.api.Test;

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

        MatchTicketVO candidateReady = service.getMatchTicket(created.getTicketId());
        assertEquals("CANDIDATE_READY", candidateReady.getMatchStatus());
        assertNotNull(candidateReady.getCurrentCandidateId());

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
    void shouldWriteKeyMemoryAndAdvancePlotAfterNpcInteraction() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        MatchTicketCreateDTO dto = new MatchTicketCreateDTO();
        dto.setScriptId(1001L);
        dto.setAllowRelaxation(true);
        dto.setClientRequestId("npc-action-flow");

        MatchTicketVO created = service.createMatchTicket(dto);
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
}
