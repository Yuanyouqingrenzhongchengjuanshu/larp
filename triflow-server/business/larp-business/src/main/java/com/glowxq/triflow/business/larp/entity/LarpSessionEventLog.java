package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("session_event_log")
@Schema(description = "Larp session event log")
public class LarpSessionEventLog implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long sessionId;
    private String eventType;
    private String speakerType;
    private String eventSummary;
    private LocalDateTime createTime;
}
