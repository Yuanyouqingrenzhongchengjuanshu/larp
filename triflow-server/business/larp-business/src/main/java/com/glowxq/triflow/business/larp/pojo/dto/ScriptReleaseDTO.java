package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Script release dto")
public class ScriptReleaseDTO implements Serializable {

    @Schema(description = "Version identifier")
    private Long versionId;

    @Schema(description = "Release note")
    private String releaseNote;

    @Schema(description = "Whether matching can be enabled after review")
    private Boolean enableMatching;
}
