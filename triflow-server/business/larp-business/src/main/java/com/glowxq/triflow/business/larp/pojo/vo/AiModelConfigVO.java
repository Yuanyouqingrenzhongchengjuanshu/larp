package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户 AI 模型配置 VO
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Data
@Schema(description = "用户 AI 模型配置")
public class AiModelConfigVO implements BaseVO {

    @Schema(description = "配置ID")
    private Long id;

    @Schema(description = "配置名称")
    private String displayName;

    @Schema(description = "提供商代码")
    private String provider;

    @Schema(description = "OpenAI 兼容接口地址")
    private String baseUrl;

    @Schema(description = "脱敏后的 API Key")
    private String apiKeyMasked;

    @Schema(description = "模型名称")
    private String modelName;

    @Schema(description = "温度参数")
    private Double temperature;

    @Schema(description = "超时时间（秒）")
    private Integer timeoutSeconds;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "是否为当前用户默认模型")
    private Boolean isDefault;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
