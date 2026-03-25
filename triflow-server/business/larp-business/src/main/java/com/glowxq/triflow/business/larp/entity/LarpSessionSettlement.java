package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("session_settlement")
@Schema(description = "Larp session settlement")
public class LarpSessionSettlement implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long sessionId;
    private Long roomId;
    private Long scriptVersionId;
    private String endingType;
    private String resultSummary;
    private LocalDateTime settledAt;
}
