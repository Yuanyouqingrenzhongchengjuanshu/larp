package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Script role batch save dto")
public class ScriptRoleBatchSaveDTO implements Serializable {

    @Schema(description = "Version identifier")
    private Long versionId;

    @Schema(description = "Role definitions")
    private List<ScriptRoleSaveDTO> roles;
}
