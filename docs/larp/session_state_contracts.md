# 沉浸式国风剧本杀平台玩家会话状态契约（Review）

## 1. 文档说明

- 当前阶段：`Review`
- 依据材料：
  - `开题报告 - 副本.docx`
  - `docs/larp/api_contract.md`
  - `docs/larp/frontend_pages.md`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/api/client/LarpPlayerController.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/MatchTicketVO.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/OpeningContextVO.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/SessionContextVO.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/NpcResponseVO.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/SessionTimelineItemVO.java`
  - `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/SessionSettlementVO.java`
  - `triflow-web/apps/web-admin/src/api/larp/types.ts`
  - `triflow-web/apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts`
- 文档目标：
  - 冻结当前已实现玩家主链路的状态、事件与接口契约
  - 区分“后端领域状态”和“前端页面状态”
  - 为后续玩家端迭代、测试和论文写作提供统一依据
- 本轮边界：
  - 只描述当前仓库已实现或已测试覆盖的文本优先 MVP
  - 未被代码或测试直接证明的内容统一标记为“待确认”

## 2. 契约范围

当前状态契约覆盖玩家主链路中的以下五段：

1. 大厅选本
2. 匹配排队
3. 成局开场
4. 局内互动
5. 结算收束

本契约只冻结以下四类对象：

- 匹配票据状态
- 房间开场状态
- 会话上下文状态
- 局内动作、事件与结算返回结构

以下内容当前不纳入本契约：

- 语音互动实时状态：待确认
- 多终局自动切换规则：待确认
- Three.js 场景运行态：当前只作为前端轻场景展示状态，不作为服务端领域状态参与流转
- 管理员强制干预房间的状态流转：待确认

## 3. 主链路状态总览

当前玩家主链路可收敛为：

`Lobby -> MatchTicket -> OpeningContext -> SessionContext -> Settlement`

其中后端领域对象与前端页面关系如下：

| 层次 | 当前对象 | 作用 |
| --- | --- | --- |
| 前端页面 | `/player/lobby`、`/player/matching/:ticketId`、`/player/rooms/:roomId/opening`、`/player/sessions/:sessionId`、`/player/sessions/:sessionId/settlement` | 承载玩家体验流转 |
| 后端领域 | `MatchTicketVO`、`OpeningContextVO`、`SessionContextVO`、`NpcResponseVO`、`SessionSettlementVO` | 承载真实状态与数据契约 |
| 页面状态 | `LOADING`、`READY`、`PENDING_MATCH`、`PREPARE`、`PLAYING`、`FINISHED` 等 | 用于前端界面展示与交互反馈 |
| 领域状态 | `PENDING_MATCH`、`CANDIDATE_READY`、`MATCHED`、`FAILED`、`CANCELLED`、`PREPARING`、`IN_GAME`、`PLAYING` | 用于主链路事实判断 |

说明：

- 页面状态不等于领域状态，不能直接当作后端枚举使用
- 当前已实现链路以文本互动为主，局内状态仍以 `SessionContextVO` 为事实源

## 4. 匹配票据状态契约

### 4.1 `MatchTicketVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `ticketId` | 本次匹配请求主标识 |
| `scriptId` | 当前匹配所属剧本 |
| `matchStatus` | 匹配领域状态 |
| `waitStage` | 当前等待阶段 |
| `waitSeconds` | 已等待秒数 |
| `estimatedWaitSeconds` | 预估等待时间 |
| `currentCandidateId` | 当前候选成局标识 |
| `candidateRoomId` | 成局后房间标识 |
| `fallbackSuggestion` | 失败或回退建议 |
| `lastUpdatedAt` | 最近状态更新时间 |
| `cancelledAt` | 取消时间 |
| `suggestions` | 当前状态下的提示列表 |

### 4.2 `matchStatus` 当前已实现值

| 状态 | 含义 | 下一步 |
| --- | --- | --- |
| `PENDING_MATCH` | 已入队，尚未形成候选局 | 继续轮询票据 |
| `CANDIDATE_READY` | 已形成候选组合，等待成局确认 | 继续轮询票据 |
| `MATCHED` | 已成局，可进入开场 | 读取 `candidateRoomId` 并请求 opening |
| `FAILED` | 当前轮匹配失败 | 展示 `fallbackSuggestion` 和 `suggestions` |
| `CANCELLED` | 玩家主动取消匹配 | 返回大厅或重新入队 |

### 4.3 等待阶段约束

当前代码与测试已证明：

- 成功流起始于 `waitStage = 1`
- 失败流会推进到 `waitStage = 3`
- `FAILED` 状态下必须返回回退建议

具体阶段时长阈值：待确认。

## 5. 开场状态契约

### 5.1 `OpeningContextVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `roomId` | 当前房间标识 |
| `sessionId` | 当前会话标识 |
| `scriptId` | 当前剧本标识 |
| `roomStatus` | 开场阶段房间状态 |
| `assignedRole` | 玩家被分配角色 |
| `openingNarrative` | 开场引导文案 |
| `currentStageId` | 当前剧情阶段标识 |
| `visibleClues` | 开场可见线索 |
| `npcSummaries` | 当前可互动 NPC 摘要 |

### 5.2 `roomStatus` 当前已实现值

| 状态 | 含义 | 来源 |
| --- | --- | --- |
| `PREPARING` | 刚完成成局，尚处于开场准备 | `getOpeningContext()` |
| `IN_GAME` | 玩家提交首轮动作后进入正式局内 | `submitAction()` 后写回 opening 上下文 |

### 5.3 开场约束

当前代码与测试已证明：

- `MATCHED` 后可用 `candidateRoomId` 获取 opening 数据
- `OpeningContextVO` 至少包含一个玩家角色、一个 NPC 摘要和一条可见线索
- 当前默认开场阶段为 `stage-opening`

角色分配方式是否支持自由选择：待确认。

## 6. 局内会话状态契约

### 6.1 `SessionContextVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `sessionId` | 当前会话标识 |
| `roomId` | 所属房间标识 |
| `scriptId` | 所属剧本标识 |
| `sessionVersion` | 会话版本号，用于客户端幂等与阶段保护 |
| `sessionStatus` | 当前会话领域状态 |
| `currentStageId` | 当前剧情阶段标识 |
| `currentStageName` | 当前剧情阶段名称 |
| `selfRole` | 玩家当前角色 |
| `visibleClues` | 当前已对玩家开放的线索 |
| `allowedActions` | 当前阶段允许动作列表 |
| `recentEvents` | 最近高价值事件摘要 |

### 6.2 `sessionStatus` 当前已实现值

| 状态 | 含义 |
| --- | --- |
| `PLAYING` | 当前会话允许继续互动 |

以下状态在前端页面状态里已出现，但本轮没有后端领域枚举证据，不应写成既定事实：

- `SETTLING`：待确认
- `FINISHED`：待确认

### 6.3 当前阶段标识

当前代码和测试已直接使用以下阶段：

| 阶段 ID | 阶段名 | 当前作用 |
| --- | --- | --- |
| `stage-opening` | 夜巡导入 | 开场阶段 |
| `stage-investigation` | 调查追问 | 首轮关键调查推进后进入 |

说明：

- 当前阶段 ID 属于样例剧本实现，不代表所有剧本都已统一采用该命名体系
- 多剧本统一阶段字典：待确认

## 7. 动作提交契约

### 7.1 `SessionActionCreateDTO` 当前字段

| 字段 | 含义 |
| --- | --- |
| `actorId` | 当前动作发起角色 |
| `actionType` | 动作类型 |
| `content` | 文本动作内容 |
| `targetRoleId` | 目标 NPC/角色 |
| `targetClueId` | 目标线索 |
| `expectedStageId` | 客户端期望阶段，用于防止过期提交 |
| `clientActionId` | 客户端动作标识 |
| `clientRequestId` | 客户端请求标识 |

### 7.2 `actionType` 当前已实现值

| 值 | 含义 |
| --- | --- |
| `SPEAK` | 对话 |
| `INSPECT` | 调查 |
| `USE_CLUE` | 使用线索 |

### 7.3 动作校验规则

当前代码已直接校验以下规则：

- `content` 不能为空
- 当前 `sessionStatus` 必须为 `PLAYING`
- 若传入 `expectedStageId`，必须与服务端当前阶段一致
- `actionType` 必须存在于 `allowedActions`

## 8. 动作返回契约

### 8.1 `NpcResponseVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `actionId` | 本轮动作标识 |
| `accepted` | 服务端是否接受该动作 |
| `requestId` | AI 请求标识 |
| `sessionVersion` | 更新后的会话版本 |
| `responseMode` | 当前响应模式 |
| `replyText` | 主回复文本 |
| `npcReplies` | NPC 回复列表 |
| `sceneAction` | 当前场景动作提示 |
| `stageTransition` | 阶段切换信息 |
| `clueUpdates` | 线索变化列表 |
| `memoryWrites` | 记忆写入摘要 |
| `settlementReady` | 是否可直接进入结算 |
| `riskNotice` | 一致性或风险提示 |

### 8.2 当前返回行为

当前代码与测试已证明：

- `accepted = true`
- `responseMode = TEXT`
- `settlementReady = false`
- 当触发调查推进时，会返回 `stageTransition`
- 返回中会附带 `clueUpdates` 和 `memoryWrites`

当前尚不能写成既定事实的内容：

- 自动终局触发：待确认
- 语音流式返回：待确认
- 多 NPC 并行动作裁定：待确认

## 9. 时间线事件契约

### 9.1 `SessionTimelineItemVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `id` | 事件标识 |
| `eventType` | 事件类型 |
| `speakerType` | 事件来源类型 |
| `eventSummary` | 事件摘要 |
| `createTime` | 事件时间 |

### 9.2 当前已实现 `eventType`

| 事件类型 | 含义 |
| --- | --- |
| `SYSTEM` | 系统引导或系统记录事件 |
| `PLAYER_ACTION` | 玩家动作 |
| `NPC_REPLY` | NPC 回复 |
| `MEMORY_WRITE` | 关键记忆写入 |
| `STAGE_TRANSITION` | 剧情阶段切换 |

### 9.3 当前已实现 `speakerType`

| 类型 | 含义 |
| --- | --- |
| `SYSTEM` | 系统 |
| `PLAYER` | 玩家 |
| `NPC` | NPC |

## 10. 结算契约

### 10.1 `SessionSettlementVO` 核心字段

| 字段 | 含义 |
| --- | --- |
| `sessionId` | 会话标识 |
| `roomId` | 房间标识 |
| `endingType` | 当前结局类型 |
| `resultSummary` | 结果摘要 |
| `settledAt` | 结算时间 |

### 10.2 当前结算边界

当前代码和测试已证明：

- 已存在 `/larp/player/sessions/{sessionId}/settlement` 返回结构
- 当前样例实现使用 `endingType = TO_BE_CONFIRMED`
- 结算摘要已明确写出“结算细节待后续补充”

因此，本轮只能确认：

- 结算页路由和返回结构已打通
- 详细胜负、评分、阵营结论仍为“待确认”

## 11. 当前代码漂移与风险点

### 11.1 页面状态与领域状态名称不一致

当前前端页面状态中使用：

- `PREPARE`
- `PLAYING`
- `FINISHED`

当前后端领域状态中使用：

- `PREPARING`
- `IN_GAME`
- `PLAYING`

这意味着：

- 前端 `pageStatus` 不能直接当作后端状态字段透传
- 后续若做 WebSocket / SSE 推送，应统一状态枚举或增加映射层

### 11.2 线索标识类型存在不一致

当前实现中：

- `OpeningContextVO.VisibleClue.clueId` 为 `Long`
- `SessionContextVO.VisibleClue.clueId` 为 `String`
- `NpcResponseVO.ClueUpdate.clueId` 也以 `String` 形式返回

当前前端通过 `LarpId = number | string` 兼容了这一差异，但后续仍建议统一，否则容易在：

- 前端缓存键
- 时间线追踪
- 线索对比

中产生隐性类型问题。

### 11.3 终局触发尚未自动化

当前 `submitAction()` 返回中固定 `settlementReady = false`，说明：

- 局内动作到结算页的自动切换条件尚未正式落地
- 目前 settlement 仍更像“结构已通、细节待补”的 MVP 占位能力

## 12. 本轮结论

- 当前玩家主链路的最小事实链已经明确：
  `PENDING_MATCH/CANDIDATE_READY/MATCHED -> PREPARING -> PLAYING -> Settlement结构可读`
- 当前真正可依赖的后端事实对象是：
  `MatchTicketVO`、`OpeningContextVO`、`SessionContextVO`、`NpcResponseVO`、`SessionTimelineItemVO`、`SessionSettlementVO`
- 当前最需要后续继续收口的不是“有没有接口”，而是：
  - 状态枚举统一
  - 线索 ID 类型统一
  - 终局自动触发规则
- 以上三项在没有进一步实现前，都不应写成“已完整完成”，应继续保留为“待确认”
