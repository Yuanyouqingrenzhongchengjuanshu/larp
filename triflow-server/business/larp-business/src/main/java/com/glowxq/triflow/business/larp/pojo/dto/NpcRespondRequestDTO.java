package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "Npc respond request dto")
public class NpcRespondRequestDTO implements Serializable {

    private Long sessionId;
    private Long roomId;
    private Long scriptId;
    private Long scriptVersionId;
    private Long npcRoleId;
    private Long roleId;
    private Long playerId;
    private String currentStageId;
    private List<Map<String, Object>> visibleClues;
    private List<String> recentEvents;
    private String userInput;
    private Map<String, Object> playerAction;
    private Map<String, Object> hardState;
    private List<Map<String, Object>> recentContext;
    private Map<String, Object> retrievalPolicy;
    private Map<String, Object> outputConstraint;
}
