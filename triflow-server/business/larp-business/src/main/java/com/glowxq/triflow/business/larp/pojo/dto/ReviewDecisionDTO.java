package com.glowxq.triflow.business.larp.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
@Schema(description = "Review decision dto")
public class ReviewDecisionDTO implements Serializable {

    private String decision;
    private String reason;
}
