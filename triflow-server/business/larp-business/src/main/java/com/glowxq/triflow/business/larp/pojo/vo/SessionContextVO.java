package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "Session context vo")
public class SessionContextVO implements BaseVO {

    private Long sessionId;
    private Long roomId;
    private Long scriptId;
    private Long sessionVersion;
    private String sessionStatus;
    private String currentStageId;
    private String currentStageName;
    private StageGuidance stageGuidance;
    private SelfRole selfRole;
    private List<VisibleClue> visibleClues;
    private List<String> allowedActions;
    private List<RecentEvent> recentEvents;

    @Data
    public static class SelfRole {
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
        private String clueId;
        private String title;
        private String status;
    }

    @Data
    public static class RecentEvent {
        private String eventId;
        private String summary;
        private LocalDateTime occurredAt;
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
