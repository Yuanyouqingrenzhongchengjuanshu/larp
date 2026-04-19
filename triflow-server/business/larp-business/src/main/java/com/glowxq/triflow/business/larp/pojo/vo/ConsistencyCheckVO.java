package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Consistency check vo")
public class ConsistencyCheckVO implements BaseVO {

    private Boolean passed;
    private String riskFlag;
    private List<String> issues;
    private List<String> warnings;
    private String suggestedFallbackReply;
}
