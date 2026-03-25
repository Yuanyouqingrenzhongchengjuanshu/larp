package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Plot graph save dto")
public class PlotGraphSaveDTO implements Serializable {

    private List<String> nodeCodes;
    private List<String> branchCodes;
    private String graphDsl;
}
