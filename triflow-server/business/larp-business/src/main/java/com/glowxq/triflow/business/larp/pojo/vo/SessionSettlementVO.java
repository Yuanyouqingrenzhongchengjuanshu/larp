package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpSessionSettlement;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Session settlement vo")
@AutoMapper(target = LarpSessionSettlement.class)
public class SessionSettlementVO implements BaseVO {

    private Long sessionId;
    private Long roomId;
    private String endingType;
    private String resultSummary;
    private LocalDateTime settledAt;
}
