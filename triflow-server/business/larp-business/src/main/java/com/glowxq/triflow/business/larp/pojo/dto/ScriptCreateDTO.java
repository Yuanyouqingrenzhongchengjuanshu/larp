package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Script create dto")
@AutoMapper(target = LarpScript.class)
public class ScriptCreateDTO implements BaseDTO {

    @NotBlank(message = "剧本标题不能为空")
    private String title;

    @NotBlank(message = "题材标签不能为空")
    private String theme;

    @NotBlank(message = "世界观不能为空")
    private String worldType;
    private String summary;

    @NotNull(message = "最少人数不能为空")
    @Min(value = 1, message = "最少人数至少为 1")
    private Integer playerCountMin;

    @NotNull(message = "最多人数不能为空")
    @Min(value = 1, message = "最多人数至少为 1")
    private Integer playerCountMax;

    @NotNull(message = "体验时长不能为空")
    @Min(value = 30, message = "体验时长至少为 30 分钟")
    private Integer expectedDurationMinutes;
    private Integer status;
    private String publishStatus;

    @AssertTrue(message = "最多人数不能小于最少人数")
    public boolean isPlayerCountRangeValid() {
        if (playerCountMin == null || playerCountMax == null) {
            return true;
        }
        return playerCountMax >= playerCountMin;
    }

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpScript.class);
    }
}
