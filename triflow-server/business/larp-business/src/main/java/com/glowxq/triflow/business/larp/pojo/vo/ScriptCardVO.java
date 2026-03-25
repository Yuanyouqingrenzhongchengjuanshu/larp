package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Script card vo")
@AutoMapper(target = LarpScript.class)
public class ScriptCardVO implements BaseVO {

    private Long id;
    private Long scriptId;
    private String title;
    private String theme;
    private String worldType;
    private Integer playerCountMin;
    private Integer playerCountMax;
    private Integer expectedDurationMinutes;
    private Boolean matchAvailability;
    private String publishStatus;
    private Long currentVersionId;
    private LocalDateTime updateTime;
}
