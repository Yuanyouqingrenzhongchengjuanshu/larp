package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Session timeline query dto")
public class SessionTimelineQueryDTO extends PageQuery {

    private String eventType;
}
