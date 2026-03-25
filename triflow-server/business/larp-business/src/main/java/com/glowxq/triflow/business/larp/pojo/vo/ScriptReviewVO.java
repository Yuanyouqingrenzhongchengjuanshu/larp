package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Script review vo")
public class ScriptReviewVO implements BaseVO {

    private Long scriptId;
    private String scriptTitle;
    private String reviewStatus;
    private LocalDateTime submitTime;
}
