package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpMatchTicket;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Match ticket create dto")
@AutoMapper(target = LarpMatchTicket.class)
public class MatchTicketCreateDTO implements BaseDTO {

    private Long playerId;
    private Long scriptId;
    private String experienceLevel;
    private List<Long> preferredRoleIds;
    private Boolean allowRelaxation;
    private Integer timeBudgetMinutes;
    private String clientRequestId;

    private List<String> interestTags;
    private List<String> gamePreferences;
    private List<String> preferredRoleTags;
    private String teamMode;
    private Integer maxWaitSeconds;

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpMatchTicket.class);
    }
}
