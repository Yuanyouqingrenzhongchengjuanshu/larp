package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("plot_node")
@Schema(description = "Larp plot node")
public class LarpPlotNode implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptVersionId;
    private String nodeCode;
    private String nodeTitle;
    private String nodeType;
    private Integer sort;
    private Integer stageOrder;
    private String summary;
}
