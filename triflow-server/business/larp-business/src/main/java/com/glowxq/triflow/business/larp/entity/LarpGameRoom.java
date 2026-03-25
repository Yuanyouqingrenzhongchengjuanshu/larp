package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("game_room")
@Schema(description = "Larp game room")
public class LarpGameRoom implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptVersionId;
    private String roomCode;
    private Integer roomStatus;
    private Long currentSessionId;
    private LocalDateTime openTime;
}
