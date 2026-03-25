package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("room_npc_binding")
@Schema(description = "Larp room npc binding")
public class LarpRoomNpcBinding implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long roomId;
    private Long roleId;
    private String npcProfileKey;
    private Integer bindingStatus;
}
