package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "Consistency check request dto")
public class ConsistencyCheckRequestDTO implements Serializable {

    private Long sessionId;
    private String candidateReply;
    private Map<String, Object> hardState;
    private List<Map<String, Object>> visibleClues;
    private Map<String, Object> branchState;
    private String checkMode;
    private Boolean strictMode;
}
