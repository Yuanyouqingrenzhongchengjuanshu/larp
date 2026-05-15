package com.glowxq.triflow.business.larp.pojo.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "Ai assist task create dto")
public class AiAssistTaskCreateDTO implements Serializable {

    private Long scriptId;
    private Long scriptVersionId;
    private Long versionId;
    private String assistType;
    private String taskType;
    private String scene;
    private Map<String, Object> contextPayload;
    private String worldType;
    private String sourceText;
    private String instruction;
    private String prompt;
    @JsonAlias({"constraints"})
    private List<String> constraintProfile;
    @Schema(description = "AI 模型配置ID，不传则使用当前用户默认模型或系统模型")
    private Long modelConfigId;
    @Schema(description = "运行时 AI 模型配置，由后端解析后转发给 AI 服务")
    private Map<String, Object> modelConfig;
}
