package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Script version create dto")
@AutoMapper(target = LarpScriptVersion.class)
public class ScriptVersionCreateDTO implements BaseDTO {

    private Integer versionNo;
    private Long sourceVersionId;
    private Integer status;
    private String releaseStatus;

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpScriptVersion.class);
    }
}
