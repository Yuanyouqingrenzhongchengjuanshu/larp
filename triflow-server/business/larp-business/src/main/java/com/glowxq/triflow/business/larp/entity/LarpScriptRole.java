package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Table("script_role")
@Schema(description = "Larp script role")
public class LarpScriptRole implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long scriptVersionId;
    private String roleCode;
    private String roleName;
    private String roleType;
    private Integer npcEnabled;
    private String publicSetting;
    private String privateSetting;
    private String speakingStyle;
    private String goalsJson;
    private String taboosJson;
    private String initialPersona;
    private String visibilityScope;
}
