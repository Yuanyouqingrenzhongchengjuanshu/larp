package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("script_version")
@Schema(description = "Larp script version")
public class LarpScriptVersion implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptId;
    private Integer versionNo;
    private Integer status;
    private String releaseStatus;
    private String releaseNote;
    private Boolean matchingRequested;
    private Long sourceVersionId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
