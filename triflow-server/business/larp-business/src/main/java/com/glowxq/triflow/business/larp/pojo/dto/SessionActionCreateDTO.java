package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Session action create dto")
public class SessionActionCreateDTO implements Serializable {

    private Long actorId;
    private String actionType;
    private String content;
    private Long targetRoleId;
    private Long targetClueId;
    private String expectedStageId;
    private String clientActionId;
    private String clientRequestId;
}
