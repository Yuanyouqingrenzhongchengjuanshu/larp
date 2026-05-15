package com.glowxq.triflow.business.larp.api.creator;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.glowxq.common.core.common.annotation.ClientApi;
import com.glowxq.common.core.common.api.BaseApi;
import com.glowxq.common.core.common.entity.ApiResult;
import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptUpdateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptVersionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCreateResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReleaseResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptVersionWorkspaceVO;
import com.glowxq.triflow.business.larp.service.LarpAiModelConfigService;
import com.glowxq.triflow.business.larp.service.LarpCreatorService;
import com.mybatisflex.core.paginate.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@Tag(name = "Larp Creator API")
@ClientApi
@SaCheckLogin
@RestController
@RequestMapping("/larp/creator")
@RequiredArgsConstructor
public class LarpCreatorController extends BaseApi {

    private final LarpCreatorService larpCreatorService;
    private final LarpAiModelConfigService aiModelConfigService;

    @Operation(summary = "Query my scripts")
    @GetMapping("/scripts")
    public ApiResult<Page<ScriptCardVO>> scripts(ScriptQueryDTO query) {
        return ApiResult.success(larpCreatorService.pageMyScripts(query));
    }

    @Operation(summary = "Create script")
    @PostMapping("/scripts")
    public ApiResult<ScriptCreateResultVO> create(@Valid @RequestBody ScriptCreateDTO dto) {
        return ApiResult.success(larpCreatorService.createScript(dto));
    }

    @Operation(summary = "Get script detail")
    @GetMapping("/scripts/{scriptId}")
    public ApiResult<ScriptDetailVO> detail(@PathVariable Long scriptId) {
        return ApiResult.success(larpCreatorService.getScriptDetail(scriptId));
    }

    @Operation(summary = "Get version workspace overview")
    @GetMapping("/script-versions/{versionId}/overview")
    public ApiResult<ScriptVersionWorkspaceVO> workspace(@PathVariable Long versionId) {
        return ApiResult.success(larpCreatorService.getVersionWorkspace(versionId));
    }

    @Operation(summary = "Update script")
    @PutMapping("/scripts/{scriptId}")
    public ApiResult<Boolean> update(@PathVariable Long scriptId, @Valid @RequestBody ScriptUpdateDTO dto) {
        dto.setId(scriptId);
        return ApiResult.success(larpCreatorService.updateScript(scriptId, dto));
    }

    @Operation(summary = "Create script version")
    @PostMapping("/scripts/{scriptId}/versions")
    public ApiResult<Long> createVersion(
            @PathVariable Long scriptId,
            @Valid @RequestBody ScriptVersionCreateDTO dto) {
        return ApiResult.success(larpCreatorService.createVersion(scriptId, dto));
    }

    @Operation(summary = "Save roles")
    @PutMapping("/script-versions/{versionId}/roles")
    public ApiResult<Boolean> saveRoles(
            @PathVariable Long versionId,
            @RequestBody ScriptRoleBatchSaveDTO dto) {
        return ApiResult.success(larpCreatorService.saveRoles(versionId, dto));
    }

    @Operation(summary = "Save plot graph")
    @PutMapping("/script-versions/{versionId}/plot-graph")
    public ApiResult<Boolean> savePlotGraph(
            @PathVariable Long versionId,
            @RequestBody PlotGraphSaveDTO dto) {
        return ApiResult.success(larpCreatorService.savePlotGraph(versionId, dto));
    }

    @Operation(summary = "Save clues")
    @PutMapping("/script-versions/{versionId}/clues")
    public ApiResult<Boolean> saveClues(
            @PathVariable Long versionId,
            @RequestBody PlotClueBatchSaveDTO dto) {
        return ApiResult.success(larpCreatorService.saveClues(versionId, dto));
    }

    @Operation(summary = "Create ai assist task")
    @PostMapping("/ai-assist/tasks")
    public ApiResult<AiAssistTaskVO> createAiAssist(@Valid @RequestBody AiAssistTaskCreateDTO dto) {
        dto.setModelConfig(aiModelConfigService.resolveRuntimeModelConfig(dto.getModelConfigId()));
        return ApiResult.success(larpCreatorService.createAiAssistTask(dto));
    }

    @Operation(summary = "Submit release")
    @PostMapping("/script-versions/{versionId}/release")
    public ApiResult<ScriptReleaseResultVO> submitRelease(
            @PathVariable Long versionId,
            @RequestBody ScriptReleaseDTO dto) {
        return ApiResult.success(larpCreatorService.submitRelease(versionId, dto));
    }
}
