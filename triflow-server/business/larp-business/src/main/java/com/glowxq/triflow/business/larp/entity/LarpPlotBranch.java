package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("plot_branch")
@Schema(description = "Larp plot branch")
public class LarpPlotBranch implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptVersionId;
    private Long fromNodeId;
    private String fromNodeCode;
    private String toNodeCode;
    private String branchCode;
    private String branchTitle;
    private String triggerRule;
    private Integer branchStatus;
    private LocalDateTime lockedAt;
}
