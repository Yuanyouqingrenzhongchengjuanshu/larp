package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpPlotSession;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Admin session detail vo")
@AutoMapper(target = LarpPlotSession.class)
public class AdminSessionDetailVO implements BaseVO {

    private Long id;
    private Long roomId;
    private Long scriptVersionId;
    private Long currentNodeId;
    private Integer sessionStatus;
    private Integer roundNo;
}
