package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Npc response vo")
public class NpcResponseVO implements BaseVO {

    private String actionId;
    private Boolean accepted;
    private String requestId;
    private Long sessionVersion;
    private String responseMode;
    private String replyText;
    private Long nextNodeId;
    private String nextNodeCode;
    private List<NpcReply> npcReplies;
    private SceneAction sceneAction;
    private StageTransition stageTransition;
    private List<ClueUpdate> clueUpdates;
    private List<MemoryWrite> memoryWrites;
    private Boolean settlementReady;
    private String riskLevel;
    private String riskNotice;

    @Data
    public static class NpcReply {
        private Long npcRoleId;
        private String roleName;
        private String replyText;
    }

    @Data
    public static class SceneAction {
        private String actionType;
        private String actionLabel;
    }

    @Data
    public static class StageTransition {
        private String fromStageId;
        private String toStageId;
        private String toStageName;
    }

    @Data
    public static class ClueUpdate {
        private String clueId;
        private String title;
        private String status;
    }

    @Data
    public static class MemoryWrite {
        private String memoryType;
        private String summary;
    }
}
