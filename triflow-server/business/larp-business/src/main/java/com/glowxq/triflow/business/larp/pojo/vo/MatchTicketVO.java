package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpMatchTicket;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "Match ticket vo")
@AutoMapper(target = LarpMatchTicket.class)
public class MatchTicketVO implements BaseVO {

    private Long id;
    private Long ticketId;
    private Long scriptId;
    private Integer status;
    private String matchStatus;
    private Integer waitStage;
    private Long roomId;
    private Long candidateRoomId;
    private Long candidateSessionId;
    private String currentCandidateId;
    private LocalDateTime enqueueTime;
    private Long waitSeconds;
    private Integer estimatedWaitSeconds;
    private String fallbackSuggestion;
    private Integer requiredPlayerCount;
    private Integer currentPlayerCount;
    private Integer confirmedPlayerCount;
    private Boolean currentPlayerConfirmed;
    private LocalDateTime lastUpdatedAt;
    private LocalDateTime cancelledAt;
    private List<String> suggestions;
}
