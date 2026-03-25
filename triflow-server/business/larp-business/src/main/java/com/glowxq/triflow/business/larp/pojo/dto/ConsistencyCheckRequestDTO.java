package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Consistency check request dto")
public class ConsistencyCheckRequestDTO implements Serializable {

    private Long sessionId;
    private String candidateReply;
    private Boolean strictMode;
}
