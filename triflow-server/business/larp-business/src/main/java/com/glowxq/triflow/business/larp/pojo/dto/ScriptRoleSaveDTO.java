package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Script role save dto")
public class ScriptRoleSaveDTO implements Serializable {

    @Schema(description = "Role identifier")
    private String roleId;

    @Schema(description = "Role name")
    private String roleName;

    @Schema(description = "Role type")
    private String roleType;

    @Schema(description = "Public setting")
    private String publicSetting;

    @Schema(description = "Private setting")
    private String privateSetting;

    @Schema(description = "Speaking style")
    private String speakingStyle;

    @Schema(description = "Role goals")
    private List<String> goals;

    @Schema(description = "Role taboos")
    private List<String> taboos;
}
