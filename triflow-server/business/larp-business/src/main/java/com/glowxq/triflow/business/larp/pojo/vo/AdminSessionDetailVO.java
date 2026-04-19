package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "Admin session detail vo")
public class AdminSessionDetailVO implements BaseVO {

    private Long sessionId;
    private Long roomId;
    private Long scriptId;
    private String sessionStatus;
    private String currentStageId;
    private String riskSummary;
    private List<RecentEventVO> recentEvents;

    @Data
    public static class RecentEventVO {

        private String eventId;
        private String summary;
        private LocalDateTime occurredAt;
    }
}
