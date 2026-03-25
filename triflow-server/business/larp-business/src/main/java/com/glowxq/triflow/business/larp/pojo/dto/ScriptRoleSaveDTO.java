package com.glowxq.triflow.business.larp.pojo.dto;

import com.glowxq.common.core.common.entity.base.BaseDTO;
import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.glowxq.common.core.util.MapStructUtils;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Script role save dto")
@AutoMapper(target = LarpScriptRole.class)
public class ScriptRoleSaveDTO implements BaseDTO {

    private Long id;
    private String roleName;
    private String roleType;
    private Integer npcEnabled;
    private String initialPersona;
    private String visibilityScope;

    @Override
    public BaseEntity buildEntity() {
        return MapStructUtils.convert(this, LarpScriptRole.class);
    }
}
