package com.glowxq.triflow.business.larp.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Script release result vo")
public class ScriptReleaseResultVO implements Serializable {

    @Schema(description = "Version identifier")
    private Long versionId;

    @Schema(description = "Release status")
    private String releaseStatus;

    @Schema(description = "Whether review is required")
    private Boolean reviewRequired;
}
