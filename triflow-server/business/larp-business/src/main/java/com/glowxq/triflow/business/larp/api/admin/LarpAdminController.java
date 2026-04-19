package com.glowxq.triflow.business.larp.api.admin;

import com.glowxq.common.core.common.annotation.AdminApi;
import com.glowxq.common.core.common.api.BaseApi;
import com.glowxq.common.core.common.entity.ApiResult;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewDecisionDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewQueueQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.RiskEventQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AdminSessionDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ReviewDecisionResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReviewVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionRiskEventVO;
import com.glowxq.triflow.business.larp.service.LarpAdminService;
import com.mybatisflex.core.paginate.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Larp Admin API")
@AdminApi
@RestController
@RequestMapping("/larp/admin")
@RequiredArgsConstructor
public class LarpAdminController extends BaseApi {

    private final LarpAdminService larpAdminService;

    @Operation(summary = "Query review queue")
    @GetMapping("/scripts/review-queue")
    public ApiResult<Page<ScriptReviewVO>> reviewQueue(ReviewQueueQueryDTO query) {
        return ApiResult.success(larpAdminService.pageReviewQueue(query));
    }

    @Operation(summary = "Submit review decision")
    @PostMapping("/scripts/{scriptId}/review-decisions")
    public ApiResult<ReviewDecisionResultVO> reviewDecision(
            @PathVariable Long scriptId,
            @RequestBody ReviewDecisionDTO dto) {
        return ApiResult.success(larpAdminService.submitReviewDecision(scriptId, dto));
    }

    @Operation(summary = "Query risk events")
    @GetMapping("/sessions/risk-events")
    public ApiResult<Page<SessionRiskEventVO>> riskEvents(RiskEventQueryDTO query) {
        return ApiResult.success(larpAdminService.pageRiskEvents(query));
    }

    @Operation(summary = "Get session detail")
    @GetMapping("/sessions/{sessionId}")
    public ApiResult<AdminSessionDetailVO> sessionDetail(@PathVariable Long sessionId) {
        return ApiResult.success(larpAdminService.getSessionDetail(sessionId));
    }
}
