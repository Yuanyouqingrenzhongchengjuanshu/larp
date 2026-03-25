package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("match_group_result")
@Schema(description = "Larp match group result")
public class LarpMatchGroupResult implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptId;
    private Integer resultStatus;
    private Long roomId;
    private LocalDateTime createTime;
}
