package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Plot graph save dto")
public class PlotGraphSaveDTO implements Serializable {

    private Long versionId;
    private List<PlotNodeItem> nodes;
    private List<PlotBranchItem> branches;

    @Data
    public static class PlotNodeItem implements Serializable {

        private String nodeId;
        private String nodeType;
        private Integer stageOrder;
        private String summary;
    }

    @Data
    public static class PlotBranchItem implements Serializable {

        private String branchId;
        private String fromNodeId;
        private String toNodeId;
        private String triggerRule;
    }
}
