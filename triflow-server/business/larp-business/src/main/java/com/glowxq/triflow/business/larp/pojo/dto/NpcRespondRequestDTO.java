package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Npc respond request dto")
public class NpcRespondRequestDTO implements Serializable {

    private Long sessionId;
    private Long roomId;
    private Long scriptId;
    private Long roleId;
    private Long playerId;
    private String currentStageId;
    private List<String> visibleClues;
    private List<String> recentEvents;
    private String userInput;
}
