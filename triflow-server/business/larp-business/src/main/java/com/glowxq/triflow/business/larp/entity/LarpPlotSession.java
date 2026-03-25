package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("plot_session")
@Schema(description = "Larp plot session")
public class LarpPlotSession implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long roomId;
    private Long scriptVersionId;
    private Long currentNodeId;
    private Integer sessionStatus;
    private Integer roundNo;
    private LocalDateTime updateTime;
}
