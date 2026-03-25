package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Opening context vo")
public class OpeningContextVO implements BaseVO {

    private Long roomId;
    private Long sessionId;
    private Long scriptId;
    private String roomStatus;
    private List<String> roleNames;
    private AssignedRole assignedRole;
    private String openingNarrative;
    private String currentStageId;
    private List<VisibleClue> visibleClues;
    private List<NpcSummary> npcSummaries;

    @Data
    public static class AssignedRole {
        private Long roleId;
        private String roleName;
    }

    @Data
    public static class VisibleClue {
        private Long clueId;
        private String title;
        private String status;
    }

    @Data
    public static class NpcSummary {
        private Long npcRoleId;
        private String roleName;
        private String shortIntro;
    }
}
