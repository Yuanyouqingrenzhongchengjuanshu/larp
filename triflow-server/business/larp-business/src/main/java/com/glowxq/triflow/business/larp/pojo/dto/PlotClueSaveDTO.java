package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Plot clue save dto")
public class PlotClueSaveDTO implements Serializable {

    @Schema(description = "Clue identifier")
    private String clueId;

    @Schema(description = "Clue title")
    private String title;

    @Schema(description = "Reveal stage identifier")
    private String revealStageId;

    @Schema(description = "Visibility rule")
    private String visibilityRule;

    @Schema(description = "Verify rule")
    private String verifyRule;
}
