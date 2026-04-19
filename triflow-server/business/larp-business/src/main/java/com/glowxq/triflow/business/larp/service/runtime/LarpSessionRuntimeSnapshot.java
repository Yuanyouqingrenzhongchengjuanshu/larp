package com.glowxq.triflow.business.larp.service.runtime;

import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import lombok.Data;

import java.util.List;

@Data
public class LarpSessionRuntimeSnapshot {

    private Long roomId;
    private Long sessionId;
    private Long scriptId;
    private Long scriptVersionId;
    private String roomStatus;
    private String sessionStatus;
    private String openingNarrative;
    private String currentStageId;
    private String currentStageName;
    private OpeningContextVO openingContext;
    private SessionContextVO sessionContext;
    private SessionSettlementVO settlement;
    private List<SessionTimelineItemVO> timeline;
    private List<NpcResponseVO.MemoryWrite> memoryWrites;
    private List<RoleProfileSnapshot> playerRoles;
    private List<RoleProfileSnapshot> npcRoles;
    private List<PlayerAssignmentSnapshot> playerAssignments;
    private List<OpeningContextVO.VisibleClue> openingClues;
    private List<SessionContextVO.VisibleClue> sessionClues;
    private List<PlotStageSnapshot> plotStages;
    private List<PlotClueSnapshot> plotClues;
    private List<PlotBranchSnapshot> plotBranches;

    @Data
    public static class RoleProfileSnapshot {
        private Long roleId;
        private String roleName;
        private String roleType;
        private String camp;
        private String publicSetting;
        private String privateSetting;
        private String speakingStyle;
        private List<String> goals;
        private List<String> taboos;
    }

    @Data
    public static class PlayerAssignmentSnapshot {
        private Long userId;
        private Long ticketId;
        private Long roleId;
        private String displayName;
        private String avatar;
    }

    @Data
    public static class PlotStageSnapshot {
        private String runtimeStageId;
        private String nodeCode;
        private String nodeType;
        private String stageName;
        private String summary;
    }

    @Data
    public static class PlotClueSnapshot {
        private String runtimeStageId;
        private String clueId;
        private String title;
    }

    @Data
    public static class PlotBranchSnapshot {
        private String runtimeStageId;
        private String fromNodeCode;
        private String toNodeCode;
        private String branchTitle;
        private String triggerRule;
    }
}
