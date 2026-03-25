package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Ai assist task create dto")
public class AiAssistTaskCreateDTO implements Serializable {

    private Long scriptId;
    private Long versionId;
    private String taskType;
    private String prompt;
}
