package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Script version workspace overview vo")
public class ScriptVersionWorkspaceVO implements BaseVO {

    private Long versionId;
    private Long scriptId;
    private Integer completionRate;
    private Integer roleCount;
    private Integer plotNodeCount;
    private Integer plotBranchCount;
    private Integer clueCount;
    private String releaseStatus;
    private String lastSavedAt;
    private List<PlotNodeVO> plotNodes;
    private List<PlotBranchVO> plotBranches;
    private List<RoleDefinitionVO> roleDefinitions;
    private List<ClueDefinitionVO> clueDefinitions;

    @Data
    @Schema(description = "Workspace plot node")
    public static class PlotNodeVO implements BaseVO {

        @Schema(description = "Node id")
        private String nodeId;

        @Schema(description = "Node type")
        private String nodeType;

        @Schema(description = "Stage order")
        private Integer stageOrder;

        @Schema(description = "Node summary")
        private String summary;
    }

    @Data
    @Schema(description = "Workspace plot branch")
    public static class PlotBranchVO implements BaseVO {

        @Schema(description = "Branch id")
        private String branchId;

        @Schema(description = "From node id")
        private String fromNodeId;

        @Schema(description = "To node id")
        private String toNodeId;

        @Schema(description = "Trigger rule")
        private String triggerRule;
    }

    @Data
    @Schema(description = "Workspace role definition")
    public static class RoleDefinitionVO implements BaseVO {

        @Schema(description = "Role id")
        private String roleId;

        @Schema(description = "Role name")
        private String roleName;

        @Schema(description = "Role type")
        private String roleType;

        @Schema(description = "Public setting")
        private String publicSetting;

        @Schema(description = "Private setting")
        private String privateSetting;

        @Schema(description = "Speaking style")
        private String speakingStyle;

        @Schema(description = "Goals")
        private List<String> goals;

        @Schema(description = "Taboos")
        private List<String> taboos;
    }

    @Data
    @Schema(description = "Workspace clue definition")
    public static class ClueDefinitionVO implements BaseVO {

        @Schema(description = "Clue id")
        private String clueId;

        @Schema(description = "Title")
        private String title;

        @Schema(description = "Reveal stage id")
        private String revealStageId;

        @Schema(description = "Visibility rule")
        private String visibilityRule;

        @Schema(description = "Verify rule")
        private String verifyRule;
    }
}
