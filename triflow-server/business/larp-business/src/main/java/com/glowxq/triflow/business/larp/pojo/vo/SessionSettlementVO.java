package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpSessionSettlement;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "Session settlement vo")
@AutoMapper(target = LarpSessionSettlement.class)
public class SessionSettlementVO implements BaseVO {

    private Long sessionId;
    private Long roomId;
    private String endingType;
    private String resultSummary;
    private LocalDateTime settledAt;
    private List<CampResult> campResult;
    private List<RoleOutcome> roleOutcome;
    private PlayerFeedback playerFeedback;

    @Data
    public static class CampResult {
        private String campName;
        private String result;
        private String summary;
    }

    @Data
    public static class RoleOutcome {
        private Long roleId;
        private String roleName;
        private String camp;
        private String result;
        private String summary;
    }

    @Data
    public static class PlayerFeedback {
        private String title;
        private String description;
        private List<FeedbackDimension> dimensions;
    }

    @Data
    public static class FeedbackDimension {
        private String code;
        private String label;
        private String hint;
    }
}
