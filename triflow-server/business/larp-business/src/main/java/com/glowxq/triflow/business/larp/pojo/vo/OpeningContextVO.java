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
    private String currentStageName;
    private StageGuidance stageGuidance;
    private List<VisibleClue> visibleClues;
    private List<NpcSummary> npcSummaries;

    @Data
    public static class AssignedRole {
        private Long roleId;
        private String roleName;
        private String roleType;
        private String camp;
        private String publicSetting;
        private String privateSetting;
        private String speakingStyle;
        private List<String> goals;
        private List<String> taboos;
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

    @Data
    public static class StageGuidance {
        private String objective;
        private String nextStepHint;
        private List<String> suggestedActions;
        private List<String> suggestedTargets;
        private List<String> suggestedClues;
    }
}
