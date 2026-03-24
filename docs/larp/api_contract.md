# 沉浸式国风剧本杀平台 API 契约文档

## 1. 文档说明

- 当前阶段：`Plan`
- 依据材料：
  - `开题报告 - 副本.docx`
  - [project_overview.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/project_overview.md)
  - [db_design.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/db_design.md)
  - [roles_and_flows.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/roles_and_flows.md)
- 可选参考：
  - [ai_interaction_and_rag.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/ai_interaction_and_rag.md)
- 文档目标：
  - 设计用户端、创作端、管理端、AI 服务调用接口
  - 明确请求参数、响应结构、错误码与权限边界
- 本轮边界：
  - 不实现 controller
  - 不实现前端请求代码
  - 没有依据的内容统一标记为“待确认”或“本方案建议”

## 2. 设计范围

本轮 API 契约只覆盖主链路和直接支撑主链路的接口：

1. 玩家选剧本、匹配、开局、互动、结算
2. 创作者建剧本、编排角色与剧情、调用 AI 辅助、提交发布
3. 管理端的基础治理与风险查询
4. Spring Boot 与 FastAPI 之间的内部 AI 调用接口

以下内容不在本轮正式契约内：

- 前端页面路由
- WebSocket 详细协议
- ORM 实体定义
- 涉及封禁、强制结局、删除数据等高风险接口的最终执行规则

## 3. 契约设计原则

- 优先服务 `MVP` 主链路，不为增强功能过度扩展接口
- 外部用户接口与内部 AI 接口分层，避免把 AI 服务直接暴露给客户端
- 结构化事实由 Spring Boot 负责，AI 服务只提供辅助生成、检索和一致性校验结果
- 关键写接口尽量支持幂等，降低多人互动与重试带来的重复提交风险
- 所有会影响剧情状态推进的接口，都要显式携带会话或阶段上下文

## 4. 统一约定

### 4.1 路径前缀

本方案建议：

- 外部业务接口统一使用 `/api/larp`
- 内部 AI 接口统一使用 `/internal/ai`

接口版本号是否采用 `/v1` 前缀，当前为待确认。

### 4.2 鉴权与请求头

本方案建议的请求头如下：

| 请求头 | 适用范围 | 说明 |
| --- | --- | --- |
| `Authorization: Bearer <token>` | 用户端 / 创作端 / 管理端 | 用户身份认证 |
| `X-Trace-Id` | 全部接口 | 调用链追踪 ID |
| `X-Idempotency-Key` | 关键写接口 | 幂等请求键，本方案建议用于匹配入队、互动动作、AI 辅助任务创建 |
| `X-Internal-Service-Token` | 内部 AI 接口 | Spring Boot 与 FastAPI 间的服务鉴权 |

### 4.3 权限边界

| 角色 | 可访问接口组 | 说明 |
| --- | --- | --- |
| 玩家 | 用户端 API | 只能访问自己的匹配票据、房间和剧情会话 |
| 创作者 | 创作端 API | 只能访问自己拥有或被授权编辑的剧本 |
| 管理员 | 管理端 API | 当前仅确认治理查询与审核类能力，更细权限分级待确认 |
| 内部服务 | AI 服务接口 | 仅允许平台后端服务调用，不对客户端开放 |

### 4.4 通用响应结构

本方案建议外部接口统一返回以下结构：

```json
{
  "code": "OK",
  "message": "success",
  "traceId": "b9d13d2b6c90402b9a8e5db4c85d5e09",
  "data": {}
}
```

错误响应结构建议如下：

```json
{
  "code": "MATCH-40901",
  "message": "玩家已在匹配队列中",
  "traceId": "b9d13d2b6c90402b9a8e5db4c85d5e09",
  "details": {
    "ticketId": "mt_10001"
  }
}
```

### 4.5 分页与时间格式

本方案建议：

- 列表接口统一使用 `pageNo`、`pageSize`
- 分页响应统一返回 `items`、`total`
- 时间字段统一返回 `ISO 8601` 字符串
- ID 命名统一使用业务语义字段，例如 `scriptId`、`ticketId`、`roomId`、`sessionId`

### 4.6 关键状态枚举

以下为本方案建议的关键状态值，后续可在实现阶段细化：

| 字段 | 建议枚举值 |
| --- | --- |
| `matchStatus` | `PENDING_MATCH` / `CANDIDATE_READY` / `MATCHED` / `CANCELLED` / `FAILED` |
| `roomStatus` | `PREPARING` / `IN_GAME` / `SETTLING` / `FINISHED` |
| `sessionStatus` | `PREPARE` / `PLAYING` / `SETTLING` / `FINISHED` |
| `riskFlag` | `NONE` / `CULTURE_HIGH_RISK` / `STATE_CONFLICT` / `EVIDENCE_INSUFFICIENT` |

## 5. 用户端 API

## 5.1 查询可匹配剧本列表

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/scripts`
- 权限：`player`

**请求参数**

| 参数 | 位置 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| `keyword` | query | 否 | 剧本名称关键字 |
| `theme` | query | 否 | 国风题材标签 |
| `playerCount` | query | 否 | 目标人数筛选 |
| `durationLevel` | query | 否 | 时长档位，本方案建议值如 `SHORT` / `MEDIUM` / `LONG` |
| `pageNo` | query | 否 | 页码，默认 `1` |
| `pageSize` | query | 否 | 每页条数，默认 `10` |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `items[].scriptId` | 剧本 ID |
| `items[].title` | 剧本名称 |
| `items[].theme` | 题材标签 |
| `items[].worldType` | 世界观类型 |
| `items[].playerCountMin` | 最低人数 |
| `items[].playerCountMax` | 最高人数 |
| `items[].expectedDurationMinutes` | 预计时长 |
| `items[].matchAvailability` | 当前是否可进入匹配 |
| `total` | 总数 |

## 5.2 查询剧本详情

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/scripts/{scriptId}`
- 权限：`player`

**路径参数**

| 参数 | 说明 |
| --- | --- |
| `scriptId` | 剧本 ID |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `scriptId` | 剧本 ID |
| `title` | 剧本名称 |
| `theme` | 题材标签 |
| `worldType` | 世界观类型 |
| `summary` | 剧本简介 |
| `playerCountMin` | 最低人数 |
| `playerCountMax` | 最高人数 |
| `expectedDurationMinutes` | 预计时长 |
| `entryStatus` | 当前入口状态 |
| `matchingNotes` | 匹配说明 |

## 5.3 创建匹配票据

**接口**

- 方法：`POST`
- 路径：`/api/larp/player/match-tickets`
- 权限：`player`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `scriptId` | 是 | 目标剧本 ID |
| `experienceLevel` | 否 | 玩家经验等级，本方案建议用于匹配软因子 |
| `preferredRoleIds` | 否 | 期望角色 ID 列表 |
| `allowRelaxation` | 否 | 是否接受等待阶段放宽策略 |
| `timeBudgetMinutes` | 否 | 可接受等待时长，本方案建议 |
| `clientRequestId` | 否 | 客户端请求幂等标识 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `ticketId` | 匹配票据 ID |
| `matchStatus` | 当前匹配状态 |
| `waitStage` | 当前等待阶段 |
| `enqueueTime` | 入队时间 |
| `estimatedWaitSeconds` | 预计等待秒数，是否提供待确认 |

**典型错误码**

- `MATCH-40901`：玩家已在匹配队列中
- `SCRIPT-40401`：剧本不存在或不可匹配

## 5.4 查询匹配状态

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/match-tickets/{ticketId}`
- 权限：`player`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `ticketId` | 匹配票据 ID |
| `matchStatus` | 当前匹配状态 |
| `waitStage` | 当前等待阶段 |
| `currentCandidateId` | 当前候选局 ID，没有则为空 |
| `candidateRoomId` | 已成局时返回房间 ID |
| `fallbackSuggestion` | 失败回退建议 |
| `lastUpdatedAt` | 最近状态更新时间 |

## 5.5 取消匹配

**接口**

- 方法：`DELETE`
- 路径：`/api/larp/player/match-tickets/{ticketId}`
- 权限：`player`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `ticketId` | 匹配票据 ID |
| `matchStatus` | 取消后的状态，建议为 `CANCELLED` |
| `cancelledAt` | 取消时间 |

## 5.6 获取开局上下文

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/rooms/{roomId}/opening`
- 权限：`player`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `roomId` | 房间 ID |
| `sessionId` | 剧情会话 ID |
| `roomStatus` | 房间状态 |
| `assignedRole.roleId` | 分配到的角色 ID |
| `assignedRole.roleName` | 角色名称 |
| `openingNarrative` | 开场说明 |
| `currentStageId` | 当前剧情阶段 |
| `visibleClues` | 当前已可见线索 |
| `npcSummaries` | 当前场景中可互动 NPC 摘要 |

## 5.7 获取会话上下文

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/sessions/{sessionId}/context`
- 权限：`player`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `sessionId` | 会话 ID |
| `sessionStatus` | 会话状态 |
| `sessionVersion` | 当前会话版本号，本方案建议用于并发控制 |
| `currentStageId` | 当前剧情阶段 ID |
| `currentStageName` | 当前剧情阶段名称 |
| `selfRole` | 当前玩家角色信息 |
| `visibleClues` | 当前玩家可见线索 |
| `allowedActions` | 当前允许动作列表 |
| `recentEvents` | 最近事件摘要 |

## 5.8 提交互动动作

**接口**

- 方法：`POST`
- 路径：`/api/larp/player/sessions/{sessionId}/actions`
- 权限：`player`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `actionType` | 是 | 动作类型，本方案建议如 `SPEAK` / `INSPECT` / `DECIDE` / `USE_CLUE` |
| `content` | 否 | 对话内容或动作描述 |
| `targetRoleId` | 否 | 目标角色 ID |
| `targetClueId` | 否 | 目标线索 ID |
| `expectedStageId` | 是 | 客户端认知中的当前阶段 ID，用于防止过期提交 |
| `clientActionId` | 否 | 客户端动作幂等 ID |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `actionId` | 服务端动作 ID |
| `accepted` | 是否受理成功 |
| `sessionVersion` | 最新会话版本号 |
| `npcReplies[]` | NPC 回复列表 |
| `sceneAction` | 本轮是否触发场景动作或分支推进 |
| `stageTransition` | 若发生阶段切换，返回切换信息 |
| `clueUpdates` | 本轮新增或状态变化的线索 |
| `settlementReady` | 是否进入可结算状态 |
| `riskNotice` | 风险提示，若 AI 输出被保守降级则返回 |

**典型错误码**

- `PLOT-40901`：当前剧情阶段不允许该操作
- `PLOT-40902`：目标线索当前不可见
- `AI-42201`：AI 结果命中高风险，被系统阻断或降级
- `AI-50301`：AI 响应超时

## 5.9 查询会话时间线

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/sessions/{sessionId}/timeline`
- 权限：`player`

**请求参数**

| 参数 | 位置 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| `cursor` | query | 否 | 时间线游标 |
| `size` | query | 否 | 拉取数量，默认 `20` |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `events[]` | 时间线事件列表 |
| `events[].eventType` | 事件类型 |
| `events[].summary` | 事件摘要 |
| `events[].occurredAt` | 发生时间 |
| `nextCursor` | 下一页游标 |

## 5.10 查询结算结果

**接口**

- 方法：`GET`
- 路径：`/api/larp/player/sessions/{sessionId}/settlement`
- 权限：`player`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `sessionId` | 会话 ID |
| `endingType` | 结局类型 |
| `campResult` | 阵营结果 |
| `roleOutcome` | 角色结果 |
| `summary` | 结算摘要 |
| `finishedAt` | 结束时间 |

## 5.11 实时事件推送通道

考虑到多人互动实时性要求，本方案建议为局内事件提供单独推送通道：

- 建议路径：`/api/larp/player/sessions/{sessionId}/stream`
- 建议用途：推送 NPC 回复、阶段切换、线索更新、系统提示
- 建议协议：`SSE` 或 `WebSocket`

具体协议选择与事件格式当前为待确认，因此不作为本轮正式 HTTP 契约的一部分。

## 6. 创作端 API

## 6.1 查询我的剧本列表

**接口**

- 方法：`GET`
- 路径：`/api/larp/creator/scripts`
- 权限：`creator`

**请求参数**

| 参数 | 位置 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| `keyword` | query | 否 | 剧本名称关键字 |
| `status` | query | 否 | 剧本状态 |
| `pageNo` | query | 否 | 页码 |
| `pageSize` | query | 否 | 每页条数 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `items[].scriptId` | 剧本 ID |
| `items[].title` | 剧本名称 |
| `items[].status` | 剧本状态 |
| `items[].latestVersionId` | 最新版本 ID |
| `items[].updatedAt` | 最近更新时间 |
| `total` | 总数 |

## 6.2 创建剧本主档

**接口**

- 方法：`POST`
- 路径：`/api/larp/creator/scripts`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `title` | 是 | 剧本名称 |
| `theme` | 是 | 国风题材标签 |
| `worldType` | 是 | 世界观类型 |
| `summary` | 否 | 剧本简介 |
| `playerCountMin` | 是 | 最低人数 |
| `playerCountMax` | 是 | 最高人数 |
| `expectedDurationMinutes` | 是 | 预计时长 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `scriptId` | 剧本 ID |
| `initialVersionId` | 初始版本 ID |
| `status` | 当前状态 |

## 6.3 查询剧本详情

**接口**

- 方法：`GET`
- 路径：`/api/larp/creator/scripts/{scriptId}`
- 权限：`creator`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `scriptId` | 剧本 ID |
| `title` | 剧本名称 |
| `theme` | 题材标签 |
| `worldType` | 世界观类型 |
| `versions` | 版本列表 |
| `currentEditableVersionId` | 当前编辑版本 ID |
| `status` | 剧本状态 |

## 6.4 创建剧本版本

**接口**

- 方法：`POST`
- 路径：`/api/larp/creator/scripts/{scriptId}/versions`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `sourceVersionId` | 否 | 源版本 ID，空则从当前主版本复制或创建空版本 |
| `versionNote` | 否 | 版本说明 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `versionId` | 新版本 ID |
| `versionNo` | 版本号 |
| `status` | 版本状态 |

## 6.5 保存角色定义

**接口**

- 方法：`PUT`
- 路径：`/api/larp/creator/script-versions/{versionId}/roles`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `roles[]` | 是 | 角色列表 |
| `roles[].roleId` | 否 | 已存在角色 ID，新增时可为空 |
| `roles[].roleName` | 是 | 角色名称 |
| `roles[].roleType` | 是 | `PLAYER` 或 `NPC` |
| `roles[].camp` | 否 | 阵营 |
| `roles[].publicProfile` | 是 | 公开设定 |
| `roles[].privateProfile` | 否 | 私密设定 |
| `roles[].speechStyle` | 否 | 说话风格 |
| `roles[].goal` | 否 | 角色目标 |
| `roles[].taboo` | 否 | 行为禁忌 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `versionId` | 版本 ID |
| `savedCount` | 保存角色数量 |
| `roleIds` | 本次生效角色 ID 列表 |

## 6.6 保存剧情图谱

**接口**

- 方法：`PUT`
- 路径：`/api/larp/creator/script-versions/{versionId}/plot-graph`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `nodes[]` | 是 | 剧情节点列表 |
| `nodes[].nodeId` | 否 | 节点 ID |
| `nodes[].nodeType` | 是 | 节点类型 |
| `nodes[].stageOrder` | 是 | 阶段顺序 |
| `nodes[].summary` | 是 | 节点摘要 |
| `branches[]` | 否 | 分支列表 |
| `branches[].branchId` | 否 | 分支 ID |
| `branches[].fromNodeId` | 是 | 起始节点 |
| `branches[].toNodeId` | 是 | 目标节点 |
| `branches[].triggerRule` | 否 | 触发规则说明 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `versionId` | 版本 ID |
| `savedNodeCount` | 保存节点数量 |
| `savedBranchCount` | 保存分支数量 |
| `graphVersion` | 图谱版本号，本方案建议 |

## 6.7 保存线索定义

**接口**

- 方法：`PUT`
- 路径：`/api/larp/creator/script-versions/{versionId}/clues`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `clues[]` | 是 | 线索列表 |
| `clues[].clueId` | 否 | 线索 ID |
| `clues[].clueName` | 是 | 线索名称 |
| `clues[].clueType` | 是 | 线索类型 |
| `clues[].revealStage` | 否 | 推荐揭示阶段 |
| `clues[].visibilityRule` | 否 | 可见性规则 |
| `clues[].verificationRule` | 否 | 验证规则 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `versionId` | 版本 ID |
| `savedClueCount` | 保存线索数量 |

## 6.8 创建 AI 创作辅助任务

**接口**

- 方法：`POST`
- 路径：`/api/larp/creator/ai-assist/tasks`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `scriptVersionId` | 是 | 目标剧本版本 ID |
| `assistType` | 是 | 本方案建议如 `GENERATE_ROLE` / `POLISH_DIALOGUE` / `EXPAND_BRANCH` / `REWRITE_SETTING` |
| `targetSection` | 否 | 目标片段标识 |
| `sourceText` | 否 | 当前原文 |
| `instruction` | 是 | 创作者补充指令 |
| `constraintProfile` | 否 | 约束项，如世界观、语气、禁忌 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `taskId` | 任务 ID |
| `assistType` | 辅助类型 |
| `suggestions[]` | AI 建议结果列表 |
| `riskNotes` | 风险提示 |

## 6.9 提交发布或可匹配申请

**接口**

- 方法：`POST`
- 路径：`/api/larp/creator/script-versions/{versionId}/release`
- 权限：`creator`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `releaseNote` | 否 | 发布说明 |
| `enableMatching` | 否 | 是否申请进入可匹配状态 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `versionId` | 版本 ID |
| `releaseStatus` | 发布状态，建议为 `PENDING_REVIEW` / `RELEASED` |
| `reviewRequired` | 是否需要管理员审核 |

说明：

- 是否必须经过管理员审核后才能进入可匹配状态：待确认

## 7. 管理端 API

当前依据材料只确认管理员属于平台治理支撑角色，因此本轮只纳入低风险治理与查询接口。

## 7.1 查询待治理剧本

**接口**

- 方法：`GET`
- 路径：`/api/larp/admin/scripts/review-queue`
- 权限：`admin`

**请求参数**

| 参数 | 位置 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| `reviewStatus` | query | 否 | 审核状态 |
| `keyword` | query | 否 | 剧本名称关键字 |
| `creatorId` | query | 否 | 创作者 ID |
| `pageNo` | query | 否 | 页码 |
| `pageSize` | query | 否 | 每页条数 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `items[].scriptId` | 剧本 ID |
| `items[].versionId` | 待审核版本 ID |
| `items[].title` | 剧本名称 |
| `items[].creatorId` | 创作者 ID |
| `items[].reviewStatus` | 审核状态 |
| `items[].submittedAt` | 提交时间 |
| `total` | 总数 |

## 7.2 提交治理结果

**接口**

- 方法：`POST`
- 路径：`/api/larp/admin/scripts/{scriptId}/review-decisions`
- 权限：`admin`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `versionId` | 是 | 审核版本 ID |
| `decision` | 是 | `APPROVE` / `REJECT` / `RETURN_FOR_UPDATE` |
| `reason` | 否 | 审核说明 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `scriptId` | 剧本 ID |
| `versionId` | 版本 ID |
| `reviewStatus` | 审核后状态 |
| `effectiveAt` | 生效时间 |

## 7.3 查询局内风险事件

**接口**

- 方法：`GET`
- 路径：`/api/larp/admin/sessions/risk-events`
- 权限：`admin`

**请求参数**

| 参数 | 位置 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| `riskType` | query | 否 | 风险类型 |
| `scriptId` | query | 否 | 剧本 ID |
| `sessionStatus` | query | 否 | 会话状态 |
| `pageNo` | query | 否 | 页码 |
| `pageSize` | query | 否 | 每页条数 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `items[].riskEventId` | 风险事件 ID |
| `items[].sessionId` | 会话 ID |
| `items[].riskType` | 风险类型 |
| `items[].riskLevel` | 风险等级 |
| `items[].summary` | 风险摘要 |
| `items[].occurredAt` | 发生时间 |
| `total` | 总数 |

## 7.4 查询会话详情

**接口**

- 方法：`GET`
- 路径：`/api/larp/admin/sessions/{sessionId}`
- 权限：`admin`

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `sessionId` | 会话 ID |
| `roomId` | 房间 ID |
| `scriptId` | 剧本 ID |
| `sessionStatus` | 会话状态 |
| `currentStageId` | 当前阶段 |
| `riskSummary` | 风险摘要 |
| `recentEvents` | 最近关键事件 |

## 8. AI 服务调用接口

本节接口是 Spring Boot 调用 FastAPI 的内部接口，不对前端直接开放。

## 8.1 创作辅助接口

**接口**

- 方法：`POST`
- 路径：`/internal/ai/creator-assist`
- 权限：`service_internal`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `scriptId` | 是 | 剧本 ID |
| `scriptVersionId` | 是 | 剧本版本 ID |
| `assistType` | 是 | 创作辅助类型 |
| `worldType` | 是 | 世界观类型 |
| `sourceText` | 否 | 原始文本 |
| `instruction` | 是 | 辅助指令 |
| `constraints` | 否 | 约束集合 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `requestId` | AI 请求 ID |
| `suggestions[]` | 建议结果 |
| `riskFlag` | 风险标记 |
| `confidenceLevel` | 置信等级 |

## 8.2 NPC 响应接口

**接口**

- 方法：`POST`
- 路径：`/internal/ai/npc/respond`
- 权限：`service_internal`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `sessionId` | 是 | 剧情会话 ID |
| `roomId` | 是 | 房间 ID |
| `scriptId` | 是 | 剧本 ID |
| `scriptVersionId` | 是 | 剧本版本 ID |
| `npcRoleId` | 是 | NPC 角色 ID |
| `playerAction` | 是 | 玩家动作结构 |
| `hardState` | 是 | 当前结构化硬状态 |
| `recentContext` | 否 | 最近热上下文 |
| `retrievalPolicy` | 否 | 检索策略 |
| `outputConstraint` | 否 | 输出约束 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `requestId` | AI 请求 ID |
| `replyText` | NPC 面向玩家的回复 |
| `sceneAction` | 建议触发的场景动作 |
| `memoryCandidates[]` | 建议写入记忆的摘要 |
| `riskFlag` | 风险标记 |
| `confidenceLevel` | 置信等级 |
| `evidenceRefs[]` | 检索证据引用 |

## 8.3 记忆写入接口

**接口**

- 方法：`POST`
- 路径：`/internal/ai/memory/upsert`
- 权限：`service_internal`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `sessionId` | 是 | 会话 ID |
| `memoryType` | 是 | 本方案建议如 `PLOT_SUMMARY` / `CLUE_MEMORY` / `ROLE_MEMORY` |
| `sourceEventId` | 否 | 来源事件 ID |
| `summaryText` | 是 | 摘要文本 |
| `tags` | 是 | 记忆标签 |
| `importance` | 否 | 重要度 |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `memoryId` | 记忆 ID |
| `memoryType` | 记忆类型 |
| `stored` | 是否写入成功 |

## 8.4 一致性校验接口

**接口**

- 方法：`POST`
- 路径：`/internal/ai/consistency/check`
- 权限：`service_internal`

**请求体**

| 字段 | 是否必填 | 说明 |
| --- | --- | --- |
| `sessionId` | 是 | 会话 ID |
| `candidateReply` | 是 | 候选回复文本 |
| `hardState` | 是 | 当前结构化状态 |
| `visibleClues` | 否 | 当前可见线索 |
| `branchState` | 否 | 当前分支状态 |
| `checkMode` | 否 | 本方案建议如 `PRE_RETURN` / `PRE_SETTLEMENT` |

**响应结构**

| 字段 | 说明 |
| --- | --- |
| `passed` | 是否通过 |
| `riskFlag` | 风险标记 |
| `issues[]` | 问题列表 |
| `suggestedFallbackReply` | 建议保守回复 |

## 9. 通用错误码

| 错误码 | HTTP 状态 | 说明 |
| --- | --- | --- |
| `COMMON-40001` | `400` | 请求参数非法 |
| `AUTH-40101` | `401` | 未登录或令牌失效 |
| `AUTH-40301` | `403` | 角色无权访问当前接口 |
| `SCRIPT-40401` | `404` | 剧本不存在或不可见 |
| `MATCH-40401` | `404` | 匹配票据不存在 |
| `MATCH-40901` | `409` | 玩家已在匹配队列中 |
| `MATCH-40902` | `409` | 候选局已过期 |
| `ROOM-40401` | `404` | 房间不存在 |
| `ROOM-40901` | `409` | 房间状态不允许当前操作 |
| `PLOT-40901` | `409` | 剧情阶段冲突 |
| `PLOT-40902` | `409` | 线索或分支当前不可操作 |
| `AI-42201` | `422` | AI 输出命中高风险，被系统阻断或降级 |
| `AI-50301` | `503` | AI 模型超时 |
| `AI-50302` | `503` | 检索或知识服务不可用 |
| `ADMIN-40301` | `403` | 管理端权限不足 |

## 10. 高风险接口边界

以下接口由于涉及数据删除、权限处理或强制状态流转，属于高风险范围，本轮只做边界说明，不纳入正式契约：

- 强制终止房间
- 强制结算会话
- 封禁用户或冻结创作者
- 直接修改已开局会话的剧情状态

原因如下：

- 这些接口会直接影响多人局内状态一致性
- 当前材料尚未给出完整治理流程与权限分级
- 若后续进入实现，必须先补充风险检查、影响面和审计规则

## 11. 待确认项

- 外部接口是否统一加 `/v1` 前缀：待确认
- 实时事件通道最终使用 `SSE` 还是 `WebSocket`：待确认
- 玩家匹配输入中的经验等级、角色偏好是否进入 `MVP`：待确认
- 创作者发布是否必须经过管理员审核：待确认
- 管理员是否负责匹配规则配置与局内人工干预：待确认
- AI 服务是否拆分更多内部接口，还是保持编排层内聚：待确认

## 12. 本轮结论

- 主链路 API 已覆盖用户端的选剧本、匹配、开局、互动与结算流程
- 创作端 API 已覆盖剧本创建、版本管理、角色编排、剧情图谱、线索定义与 AI 辅助
- 管理端接口当前收敛为治理审核与风险查询，避免越过现有依据扩展高风险能力
- AI 服务调用接口已明确输入输出边界，可直接作为 Spring Boot 与 FastAPI 的后续对接依据
