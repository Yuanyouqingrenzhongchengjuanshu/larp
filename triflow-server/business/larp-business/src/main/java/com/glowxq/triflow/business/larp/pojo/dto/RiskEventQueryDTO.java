package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Risk event query dto")
public class RiskEventQueryDTO extends PageQuery {

    private Long sessionId;
    private String riskLevel;
}
