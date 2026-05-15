package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户 AI 模型配置保存 DTO
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Data
@Schema(description = "用户 AI 模型配置保存参数")
public class AiModelConfigSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置ID，更新时传入")
    private Long id;

    @NotBlank(message = "配置名称不能为空")
    @Schema(description = "配置名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String displayName;

    @NotBlank(message = "提供商代码不能为空")
    @Schema(description = "提供商代码", requiredMode = Schema.RequiredMode.REQUIRED, example = "openai-compatible")
    private String provider;

    @NotBlank(message = "接口地址不能为空")
    @Schema(description = "OpenAI 兼容接口地址", requiredMode = Schema.RequiredMode.REQUIRED)
    private String baseUrl;

    @Schema(description = "API Key，更新时为空表示沿用原值")
    private String apiKey;

    @NotBlank(message = "模型名称不能为空")
    @Schema(description = "模型名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String modelName;

    @Schema(description = "温度参数", example = "0.2")
    private Double temperature = 0.2D;

    @Schema(description = "超时时间（秒）", example = "60")
    private Integer timeoutSeconds = 60;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled = true;

    @Schema(description = "是否设为默认", example = "false")
    private Boolean isDefault = false;
}
