package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Schema(description = "Ai assist task vo")
public class AiAssistTaskVO implements BaseVO {

    private Long taskId;
    private String assistType;
    private String status;
    private String previewText;
    private List<String> suggestions;
    private List<String> riskNotes;
    private String operationMode;
    private Map<String, Object> structuredPayload;
}
