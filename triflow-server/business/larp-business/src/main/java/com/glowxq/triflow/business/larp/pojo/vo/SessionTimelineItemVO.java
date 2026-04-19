package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpSessionEventLog;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Session timeline item vo")
@AutoMapper(target = LarpSessionEventLog.class)
public class SessionTimelineItemVO implements BaseVO {

    private Long id;
    private String eventType;
    private String speakerType;
    private Long speakerUserId;
    private Long speakerRoleId;
    private String speakerDisplayName;
    private String speakerRoleName;
    private String speakerAvatar;
    private String eventSummary;
    private LocalDateTime createTime;
}
