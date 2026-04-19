package com.glowxq.triflow.business.larp.pojo.vo;

import com.glowxq.common.core.common.entity.base.BaseVO;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import io.github.linpeilie.annotations.AutoMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Script detail vo")
@AutoMapper(target = LarpScript.class)
public class ScriptDetailVO implements BaseVO {

    private Long id;
    private Long scriptId;
    private String title;
    private String theme;
    private String worldType;
    private String summary;
    private Integer playerCountMin;
    private Integer playerCountMax;
    private Integer expectedDurationMinutes;
    private String entryStatus;
    private List<String> matchingNotes;
    private Integer status;
    private String publishStatus;
    private Long currentVersionId;
    private Long currentEditableVersionId;
    private List<VersionSummary> versions;

    @Data
    public static class VersionSummary {

        private Long versionId;
        private String versionNo;
        private String releaseStatus;
        private String updatedAt;
    }
}
