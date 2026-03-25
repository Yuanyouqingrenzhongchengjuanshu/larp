package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Script release dto")
public class ScriptReleaseDTO implements Serializable {

    private String releaseMode;
    private String note;
}
