package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("session_stage_snapshot")
@Schema(description = "Larp session stage snapshot")
public class LarpSessionStageSnapshot implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long sessionId;
    private String stageCode;
    private Long currentNodeId;
    private Integer snapshotVersion;
    private LocalDateTime createTime;
}
