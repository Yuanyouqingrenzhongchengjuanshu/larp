package com.glowxq.triflow.business.larp.entity;

import com.glowxq.common.core.common.entity.base.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Table("session_branch_state")
@Schema(description = "Larp session branch state")
public class LarpSessionBranchState implements BaseEntity {

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long sessionId;
    private Long branchId;
    private Integer branchStatus;
    private LocalDateTime lockedAt;
}
