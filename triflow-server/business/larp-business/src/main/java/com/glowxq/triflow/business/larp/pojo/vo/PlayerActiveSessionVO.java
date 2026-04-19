package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Player active session vo")
public class PlayerActiveSessionVO implements BaseVO {

    private Long sessionId;
    private Long roomId;
    private Long scriptId;
    private String sessionStatus;
    private String currentStageId;
    private String currentStageName;
    private LocalDateTime lastActiveAt;
}
