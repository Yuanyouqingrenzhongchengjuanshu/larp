package com.glowxq.triflow.business.larp.api.internal;

import com.glowxq.common.core.common.api.BaseApi;
import com.glowxq.common.core.common.entity.ApiResult;
import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Larp Internal AI API")
@RestController
@RequestMapping("/internal/ai/larp")
@RequiredArgsConstructor
public class LarpInternalAiController extends BaseApi {

    private final LarpInternalAiService larpInternalAiService;

    @Operation(summary = "Creator assist")
    @PostMapping("/creator-assist")
    public ApiResult<AiAssistTaskVO> creatorAssist(@Valid @RequestBody CreatorAiAssistRequestDTO dto) {
        return ApiResult.success(larpInternalAiService.creatorAssist(dto));
    }

    @Operation(summary = "Npc respond")
    @PostMapping("/npc/respond")
    public ApiResult<NpcResponseVO> npcRespond(@Valid @RequestBody NpcRespondRequestDTO dto) {
        return ApiResult.success(larpInternalAiService.npcRespond(dto));
    }

    @Operation(summary = "Memory upsert")
    @PostMapping("/memory/upsert")
    public ApiResult<Boolean> upsertMemory(@Valid @RequestBody MemoryUpsertRequestDTO dto) {
        return ApiResult.success(larpInternalAiService.upsertMemory(dto));
    }

    @Operation(summary = "Consistency check")
    @PostMapping("/consistency/check")
    public ApiResult<ConsistencyCheckVO> checkConsistency(@Valid @RequestBody ConsistencyCheckRequestDTO dto) {
        return ApiResult.success(larpInternalAiService.checkConsistency(dto));
    }
}
