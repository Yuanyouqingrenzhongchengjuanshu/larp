package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Plot clue save dto")
@AutoMapper(target = LarpPlotClue.class)
public class PlotClueSaveDTO implements BaseDTO {

    private Long id;
    private Long nodeId;
    private String clueCode;
    private String clueTitle;
    private String visibilityScope;
    private Integer clueStatus;

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpPlotClue.class);
    }
}
