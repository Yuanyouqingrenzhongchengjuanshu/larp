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
    private SelfRole selfRole;
    private List<VisibleClue> visibleClues;
    private List<String> allowedActions;
    private List<RecentEvent> recentEvents;

    @Data
    public static class SelfRole {
        private Long roleId;
        private String roleName;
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
}
