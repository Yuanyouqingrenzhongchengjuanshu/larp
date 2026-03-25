package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Ai assist task vo")
public class AiAssistTaskVO implements BaseVO {

    private Long taskId;
    private String status;
    private String previewText;
}
