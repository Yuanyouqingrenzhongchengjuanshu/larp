package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Session risk event vo")
public class SessionRiskEventVO implements BaseVO {

    private Long riskEventId;
    private Long sessionId;
    private String riskType;
    private Long scriptId;
    private String sessionStatus;
    private LocalDateTime occurredAt;
    private String summary;
}
