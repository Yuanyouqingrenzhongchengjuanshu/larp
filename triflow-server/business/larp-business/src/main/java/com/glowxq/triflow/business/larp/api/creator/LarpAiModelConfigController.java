package com.glowxq.triflow.business.larp.api.creator;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.glowxq.common.core.common.annotation.ClientApi;
import com.glowxq.common.core.common.api.BaseApi;
import com.glowxq.common.core.common.entity.ApiResult;
import com.glowxq.triflow.business.larp.pojo.dto.AiModelConfigSaveDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiModelConfigVO;
import com.glowxq.triflow.business.larp.service.LarpAiModelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 创作者 AI 模型配置接口
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Tag(name = "Larp Creator AI Model Config API")
@ClientApi
@SaCheckLogin
@RestController
@RequestMapping("/larp/creator/ai-model-configs")
@RequiredArgsConstructor
public class LarpAiModelConfigController extends BaseApi {

    private final LarpAiModelConfigService aiModelConfigService;

    @Operation(summary = "Query my AI model configs")
    @GetMapping
    public ApiResult<List<AiModelConfigVO>> listMine() {
        return ApiResult.success(aiModelConfigService.listMine());
    }

    @Operation(summary = "Save my AI model config")
    @PostMapping
    public ApiResult<AiModelConfigVO> saveMine(@Valid @RequestBody AiModelConfigSaveDTO dto) {
        return ApiResult.success(aiModelConfigService.saveMine(dto));
    }

    @Operation(summary = "Delete my AI model config")
    @DeleteMapping("/{id}")
    public ApiResult<Void> deleteMine(@PathVariable Long id) {
        aiModelConfigService.deleteMine(id);
        return ApiResult.success();
    }

    @Operation(summary = "Set my default AI model config")
    @PostMapping("/{id}/set-default")
    public ApiResult<Void> setDefaultMine(@PathVariable Long id) {
        aiModelConfigService.setDefaultMine(id);
        return ApiResult.success();
    }

    @Operation(summary = "Use system default AI model")
    @PostMapping("/use-system-default")
    public ApiResult<Void> useSystemDefault() {
        aiModelConfigService.clearDefaultMine();
        return ApiResult.success();
    }
}
