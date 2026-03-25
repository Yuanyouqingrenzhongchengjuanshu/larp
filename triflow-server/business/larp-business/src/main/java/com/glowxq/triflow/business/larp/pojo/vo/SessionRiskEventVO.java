package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Session risk event vo")
public class SessionRiskEventVO implements BaseVO {

    private Long eventId;
    private Long sessionId;
    private String riskType;
    private String riskLevel;
    private LocalDateTime detectedAt;
}
