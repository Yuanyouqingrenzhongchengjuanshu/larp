package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Script create result vo")
public class ScriptCreateResultVO implements BaseVO {

    private Long scriptId;
    private Long initialVersionId;
    private String status;
}
