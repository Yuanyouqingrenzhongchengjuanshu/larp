package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("plot_clue")
@Schema(description = "Larp plot clue")
public class LarpPlotClue implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptVersionId;
    private Long nodeId;
    private String revealStageCode;
    private String clueCode;
    private String clueTitle;
    private String visibilityScope;
    private String verifyRule;
    private Integer clueStatus;
}
