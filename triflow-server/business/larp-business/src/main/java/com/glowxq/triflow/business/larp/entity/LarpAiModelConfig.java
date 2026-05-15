package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户 AI 模型配置
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Data
@Table("larp_ai_model_config")
@Schema(description = "用户 AI 模型配置")
public class LarpAiModelConfig implements BaseEntity {

    /**
     * 主键ID
     */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 配置名称
     */
    private String displayName;

    /**
     * 提供商代码
     */
    private String provider;

    /**
     * OpenAI 兼容接口地址
     */
    private String baseUrl;

    /**
     * API Key
     */
    private String apiKey;

    /**
     * 模型名称
     */
    private String modelName;

    /**
     * 温度参数
     */
    private Double temperature;

    /**
     * 超时时间（秒）
     */
    private Integer timeoutSeconds;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 是否为当前用户默认模型
     */
    private Boolean defaultFlag;

    /**
     * 租户ID
     */
    private String tenantId;

    /**
     * 数据权限部门ID
     */
    private Long deptId;

    /**
     * 创建者ID
     */
    private Long createBy;

    /**
     * 更新者ID
     */
    private Long updateBy;

    /**
     * 逻辑删除标记
     */
    @Column(isLogicDelete = true)
    private Integer deleted;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
