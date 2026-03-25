package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("room_player")
@Schema(description = "Larp room player")
public class LarpRoomPlayer implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long roomId;
    private Long playerId;
    private Long roleId;
    private Integer seatNo;
    private Integer readyStatus;
}
