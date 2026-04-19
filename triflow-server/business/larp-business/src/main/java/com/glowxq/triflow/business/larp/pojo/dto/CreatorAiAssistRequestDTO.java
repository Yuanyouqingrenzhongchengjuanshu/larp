package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "Creator ai assist request dto")
public class CreatorAiAssistRequestDTO implements Serializable {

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
    private List<String> constraintProfile;
}
