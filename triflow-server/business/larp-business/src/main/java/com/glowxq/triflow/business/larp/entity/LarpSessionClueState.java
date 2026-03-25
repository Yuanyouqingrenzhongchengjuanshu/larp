package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("session_clue_state")
@Schema(description = "Larp session clue state")
public class LarpSessionClueState implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long sessionId;
    private Long clueId;
    private Integer clueStatus;
    private Long holderPlayerId;
    private String visibleScope;
}
