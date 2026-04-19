package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("script")
@Schema(description = "Larp script")
public class LarpScript implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String title;
    private String theme;
    private String worldType;
    private String summary;
    private Integer playerCountMin;
    private Integer playerCountMax;
    private Integer expectedDurationMinutes;
    private Integer status;
    private String publishStatus;
    private Long creatorId;
    private Long currentVersionId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
