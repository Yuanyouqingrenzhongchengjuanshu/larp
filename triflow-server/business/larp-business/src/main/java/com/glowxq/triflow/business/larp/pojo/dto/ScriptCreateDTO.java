package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Script create dto")
@AutoMapper(target = LarpScript.class)
public class ScriptCreateDTO implements BaseDTO {

    @NotBlank
    private String title;
    private String theme;
    private String summary;
    private Integer status;
    private String publishStatus;

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpScript.class);
    }
}
