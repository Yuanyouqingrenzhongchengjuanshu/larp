package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Plot clue batch save dto")
public class PlotClueBatchSaveDTO implements Serializable {

    @Schema(description = "Version identifier")
    private Long versionId;

    @Schema(description = "Clue definitions")
    private List<PlotClueSaveDTO> clues;
}
