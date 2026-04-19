package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Script query dto")
public class ScriptQueryDTO extends PageQuery {

    private String keyword;
    private String theme;
    private Integer playerCount;
    private String durationLevel;
    private String status;
    private String publishStatus;
    private Long creatorId;
}
