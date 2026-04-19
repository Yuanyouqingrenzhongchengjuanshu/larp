package com.glowxq.triflow.business.larp.api.client;

import com.glowxq.common.core.common.annotation.ClientApi;
import com.glowxq.common.core.common.api.BaseApi;
import com.glowxq.common.core.common.entity.ApiResult;
import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionTimelineQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.glowxq.triflow.business.larp.service.LarpPlayerService;
import com.mybatisflex.core.paginate.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Larp Player API")
@ClientApi
@RestController
@RequestMapping("/larp/player")
@RequiredArgsConstructor
public class LarpPlayerController extends BaseApi {

    private final LarpPlayerService larpPlayerService;

    @Operation(summary = "Query matchable scripts")
    @GetMapping("/scripts")
    public ApiResult<Page<ScriptCardVO>> scripts(ScriptQueryDTO query) {
        return ApiResult.success(larpPlayerService.pageScripts(query));
    }

    @Operation(summary = "Get script detail")
    @GetMapping("/scripts/{scriptId}")
    public ApiResult<ScriptDetailVO> detail(@PathVariable Long scriptId) {
        return ApiResult.success(larpPlayerService.getScriptDetail(scriptId));
    }

    @Operation(summary = "Create match ticket")
    @PostMapping("/match-tickets")
    public ApiResult<MatchTicketVO> createMatchTicket(@Valid @RequestBody MatchTicketCreateDTO dto) {
        return ApiResult.success(larpPlayerService.createMatchTicket(dto));
    }

    @Operation(summary = "Query match ticket")
    @GetMapping("/match-tickets/{ticketId}")
    public ApiResult<MatchTicketVO> ticket(@PathVariable Long ticketId) {
        return ApiResult.success(larpPlayerService.getMatchTicket(ticketId));
    }

    @Operation(summary = "Confirm match ticket")
    @PostMapping("/match-tickets/{ticketId}/accept")
    public ApiResult<MatchTicketVO> accept(@PathVariable Long ticketId) {
        return ApiResult.success(larpPlayerService.confirmMatchTicket(ticketId));
    }

    @Operation(summary = "Cancel match ticket")
    @DeleteMapping("/match-tickets/{ticketId}")
    public ApiResult<MatchTicketVO> cancel(@PathVariable Long ticketId) {
        return ApiResult.success(larpPlayerService.cancelMatchTicket(ticketId));
    }

    @Operation(summary = "Get opening context")
    @GetMapping("/rooms/{roomId}/opening")
    public ApiResult<OpeningContextVO> opening(@PathVariable Long roomId) {
        return ApiResult.success(larpPlayerService.getOpeningContext(roomId));
    }

    @Operation(summary = "Get active session")
    @GetMapping("/active-session")
    public ApiResult<PlayerActiveSessionVO> activeSession() {
        return ApiResult.success(larpPlayerService.getActiveSession());
    }

    @Operation(summary = "Clear active session")
    @DeleteMapping("/active-session")
    public ApiResult<Void> clearActiveSession() {
        larpPlayerService.clearActiveSession();
        return ApiResult.success();
    }

    @Operation(summary = "Get session context")
    @GetMapping("/sessions/{sessionId}/context")
    public ApiResult<SessionContextVO> context(@PathVariable Long sessionId) {
        return ApiResult.success(larpPlayerService.getSessionContext(sessionId));
    }

    @Operation(summary = "Submit player action")
    @PostMapping("/sessions/{sessionId}/actions")
    public ApiResult<NpcResponseVO> action(
            @PathVariable Long sessionId,
            @Valid @RequestBody SessionActionCreateDTO dto) {
        return ApiResult.success(larpPlayerService.submitAction(sessionId, dto));
    }

    @Operation(summary = "Query timeline")
    @GetMapping("/sessions/{sessionId}/timeline")
    public ApiResult<Page<SessionTimelineItemVO>> timeline(
            @PathVariable Long sessionId,
            SessionTimelineQueryDTO query) {
        return ApiResult.success(larpPlayerService.pageTimeline(sessionId, query));
    }

    @Operation(summary = "Get settlement")
    @GetMapping("/sessions/{sessionId}/settlement")
    public ApiResult<SessionSettlementVO> settlement(@PathVariable Long sessionId) {
        return ApiResult.success(larpPlayerService.getSettlement(sessionId));
    }
}
