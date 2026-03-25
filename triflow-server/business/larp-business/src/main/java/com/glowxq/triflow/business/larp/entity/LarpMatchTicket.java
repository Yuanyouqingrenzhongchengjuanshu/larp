package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("match_ticket")
@Schema(description = "Larp match ticket")
public class LarpMatchTicket implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long playerId;
    private Long scriptId;
    private Integer status;
    private Integer waitStage;
    private Long roomId;
    private LocalDateTime enqueueTime;
}
