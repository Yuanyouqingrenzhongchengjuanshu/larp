package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Memory upsert request dto")
public class MemoryUpsertRequestDTO implements Serializable {

    private Long sessionId;
    private String memoryType;
    private String sourceEventId;
    private String summaryText;
    private List<String> tags;
    private Double importance;
    private List<String> memoryFragments;
}
