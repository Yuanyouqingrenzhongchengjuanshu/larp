# 沉浸式国风剧本杀平台前端页面树与信息架构

## 1. 文档说明

- 当前阶段：`Plan`
- 依据材料：
  - `开题报告 - 副本.docx`
  - [project_overview.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/project_overview.md)
  - [roles_and_flows.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/roles_and_flows.md)
  - [api_contract.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/api_contract.md)
- 可选参考：
  - [mvp_scope.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/mvp_scope.md)
- 文档目标：
  - 设计首页、大厅、匹配、剧本房间、创作台、管理页等页面结构
  - 梳理关键路由、页面状态与交互入口
  - 说明页面与 API 契约之间的对应关系
- 本轮边界：
  - 不写前端组件代码
  - 不做视觉细节稿
  - 没有依据的内容统一标记为“待确认”或“本方案建议”

## 2. 设计目标与原则

根据开题报告、项目总览、角色流程与 API 契约，前端信息架构应满足以下目标：

- 覆盖创作者、玩家、管理员三类前台使用角色
- 优先承载 `MVP` 主链路：创作辅助 -> 组队匹配 -> 开局 -> 互动 -> 结算
- 页面结构要与 API 分层保持一致，避免前端入口和后端职责脱节
- 把“沉浸式房间体验”与“结构化操作入口”放在同一前端体系中，而不是拆成割裂产品

本方案建议遵守以下原则：

- 公共入口、玩家端、创作端、管理端分区明确
- 玩家端以单局体验流转为主线
- 创作端以“剧本 -> 版本 -> 角色/剧情/线索/AI 辅助 -> 发布”作为主线
- 管理端只覆盖当前已确认的治理与查询能力，不扩展高风险操作页

## 3. 前端入口分区

本方案建议将前端页面分为四个入口层次：

| 分区 | 面向角色 | 定位 | 说明 |
| --- | --- | --- | --- |
| 公共入口层 | 未登录用户 / 所有角色 | 品牌展示与路径分流 | 承担首页和登录入口 |
| 玩家端 | 玩家 | 游玩主链路 | 从大厅、匹配到房间和结算 |
| 创作端 | 创作者 | 创作主链路 | 从剧本列表进入可视化创作台 |
| 管理端 | 管理员 | 治理支撑链路 | 审核、风险查询、会话查看 |

说明：

- 是否采用单应用多角色路由，还是多前端入口部署，当前为待确认
- 本文先按统一路由树设计，后续可在实现阶段决定是否拆分部署

## 4. 页面树总览

以下路由命名为本方案建议。

```text
/
/login

/player
  /player/lobby
  /player/scripts/:scriptId
  /player/matching/:ticketId
  /player/rooms/:roomId/opening
  /player/sessions/:sessionId
  /player/sessions/:sessionId/settlement

/creator
  /creator/scripts
  /creator/scripts/new
  /creator/scripts/:scriptId
  /creator/script-versions/:versionId/overview
  /creator/script-versions/:versionId/roles
  /creator/script-versions/:versionId/plot
  /creator/script-versions/:versionId/clues
  /creator/script-versions/:versionId/ai-assist
  /creator/script-versions/:versionId/release

/admin
  /admin/review-queue
  /admin/scripts/:scriptId/review
  /admin/risk-events
  /admin/sessions/:sessionId
```

## 5. 公共入口层页面

| 页面 | 本方案建议路由 | 页面目标 | 核心信息块 | 主要状态 | 主要入口 / 出口 | 主接口 |
| --- | --- | --- | --- | --- | --- | --- |
| 首页 | `/` | 对外说明平台价值，并分流到玩家、创作者、管理员路径 | 项目介绍、国风题材价值、玩家入口、创作者入口、登录入口 | `INIT` / `READY` | 入口：站点根路径；出口：登录页、玩家大厅、创作台 | 当前不依赖主链路业务接口，可静态承载 |
| 登录页 | `/login` | 完成统一登录并进入对应角色入口 | 登录表单、角色识别结果、跳转说明 | `INIT` / `SUBMITTING` / `ERROR` / `SUCCESS` | 入口：首页；出口：按角色跳转 `/player/lobby`、`/creator/scripts`、`/admin/review-queue` | 认证接口未在本轮材料中展开，待确认 |

说明：

- 开题报告和现有文档未展开认证系统，因此登录页只保留为支撑页
- 是否存在多角色切换页或统一工作台首页：待确认

## 6. 玩家端页面信息架构

## 6.1 玩家端主链路

本方案建议的玩家端主链路如下：

`首页 -> 大厅 -> 剧本详情 -> 匹配页 -> 开局页 -> 剧本房间 -> 结算页`

## 6.2 页面清单

| 页面 | 本方案建议路由 | 页面目标 | 核心信息块 | 主要状态 | 主要入口 / 出口 | 主接口 |
| --- | --- | --- | --- | --- | --- | --- |
| 玩家大厅 | `/player/lobby` | 让玩家浏览可进入的剧本，并进入匹配主链路 | 剧本筛选区、剧本卡片区、匹配入口区、当前匹配提示 | `LOADING` / `READY` / `EMPTY` / `ERROR` | 入口：首页或登录页；出口：剧本详情页 | `GET /api/larp/player/scripts` |
| 剧本详情 | `/player/scripts/:scriptId` | 展示单个剧本的基本信息，并触发匹配 | 剧本简介、题材与世界观、人数时长、匹配说明、开始匹配按钮 | `LOADING` / `READY` / `ERROR` / `UNAVAILABLE` | 入口：大厅卡片；出口：匹配页 | `GET /api/larp/player/scripts/{scriptId}`、`POST /api/larp/player/match-tickets` |
| 匹配页 | `/player/matching/:ticketId` | 展示当前匹配状态，支撑等待、取消与成局跳转 | 当前剧本摘要、匹配状态卡、等待阶段、回退建议、取消按钮 | `PENDING_MATCH` / `CANDIDATE_READY` / `MATCHED` / `FAILED` / `CANCELLED` | 入口：剧本详情页；出口：开局页或返回大厅 | `GET /api/larp/player/match-tickets/{ticketId}`、`DELETE /api/larp/player/match-tickets/{ticketId}` |
| 开局页 | `/player/rooms/:roomId/opening` | 将已成局玩家正式带入剧情 | 房间摘要、分配角色、开场叙事、NPC 摘要、进入房间按钮 | `LOADING` / `READY` / `ERROR` / `ROOM_INVALID` | 入口：匹配页；出口：剧本房间页 | `GET /api/larp/player/rooms/{roomId}/opening` |
| 剧本房间 | `/player/sessions/:sessionId` | 承载沉浸互动、线索查看、剧情推进与实时反馈 | 场景区、角色与阶段信息区、NPC 对话区、动作输入区、线索区、事件时间线区、系统提示区 | `PREPARE` / `PLAYING` / `SETTLING` / `FINISHED` / `ERROR` | 入口：开局页；出口：结算页 | `GET /api/larp/player/sessions/{sessionId}/context`、`POST /api/larp/player/sessions/{sessionId}/actions`、`GET /api/larp/player/sessions/{sessionId}/timeline`、`/api/larp/player/sessions/{sessionId}/stream` |
| 结算页 | `/player/sessions/:sessionId/settlement` | 展示本局结局与角色结果，作为单局收束出口 | 结局摘要、阵营结果、角色结果、过程总结、返回大厅入口 | `LOADING` / `READY` / `ERROR` | 入口：剧本房间页；出口：大厅 | `GET /api/larp/player/sessions/{sessionId}/settlement` |

## 6.3 剧本房间页内部信息架构

剧本房间是玩家端的核心页面，本方案建议内部按以下六个区块组织：

| 区块 | 作用 | 对应信息来源 |
| --- | --- | --- |
| 场景区 | 承载 Three.js 基础轻场景、阶段氛围与 NPC / 线索位置表达 | 当前阶段、房间上下文、NPC 摘要、可见线索；独立场景资源接口仍待扩展 |
| 角色状态区 | 展示玩家角色、当前阶段、房间状态 | `GET /api/larp/player/sessions/{sessionId}/context` |
| NPC 对话区 | 展示 NPC 回复和关键系统提示 | `POST /actions`、实时事件流 |
| 动作输入区 | 承载说话、调查、决策、使用线索等动作入口 | `POST /api/larp/player/sessions/{sessionId}/actions` |
| 线索区 | 展示当前可见线索与线索状态变化 | `GET /context`、`POST /actions` 返回的 `clueUpdates` |
| 时间线区 | 回看最近关键事件，帮助理解剧情推进 | `GET /timeline`、实时事件流 |

说明：

- 是否拆分出独立全屏场景页，例如 `/player/sessions/:sessionId/scene`：待确认
- `MVP` 更建议把场景区嵌入剧本房间主页面，而不是拆成独立游玩子应用

## 7. 创作端页面信息架构

## 7.1 创作端主链路

本方案建议的创作端主链路如下：

`创作台首页 -> 创建或进入剧本 -> 进入版本工作台 -> 编辑角色 / 剧情 / 线索 -> AI 辅助 -> 发布申请`

## 7.2 页面清单

| 页面 | 本方案建议路由 | 页面目标 | 核心信息块 | 主要状态 | 主要入口 / 出口 | 主接口 |
| --- | --- | --- | --- | --- | --- | --- |
| 创作台首页 | `/creator/scripts` | 统一承载剧本列表与创建入口 | 剧本列表、状态筛选、最近编辑、创建按钮 | `LOADING` / `READY` / `EMPTY` / `ERROR` | 入口：首页或登录页；出口：新建剧本页、剧本总览页 | `GET /api/larp/creator/scripts` |
| 新建剧本页 | `/creator/scripts/new` | 创建剧本主档 | 基础信息表单、题材与世界观、人数时长、创建按钮 | `INIT` / `SUBMITTING` / `ERROR` / `SUCCESS` | 入口：创作台首页；出口：剧本总览页 | `POST /api/larp/creator/scripts` |
| 剧本总览页 | `/creator/scripts/:scriptId` | 展示剧本主档、版本列表与工作台入口 | 剧本主信息、版本列表、创建新版本、进入当前版本按钮 | `LOADING` / `READY` / `EMPTY_VERSION` / `ERROR` | 入口：创作台首页；出口：版本工作台各子页 | `GET /api/larp/creator/scripts/{scriptId}`、`POST /api/larp/creator/scripts/{scriptId}/versions` |
| 版本总览页 | `/creator/script-versions/:versionId/overview` | 作为版本工作台入口，概览当前版本结构与完成度 | 版本信息、完成度、角色数量、节点数量、线索数量、发布状态 | `LOADING` / `READY` / `ERROR` | 入口：剧本总览页；出口：角色页、剧情页、线索页、AI 辅助页、发布页 | 主要依赖剧本详情聚合数据，版本详情独立接口当前待确认 |
| 角色编辑页 | `/creator/script-versions/:versionId/roles` | 编辑玩家角色与 AI NPC 角色设定 | 角色列表、角色表单、公开设定、私密设定、语言风格、目标禁忌 | `LOADING` / `EDITING` / `SAVING` / `ERROR` | 入口：版本工作台；出口：剧情页、AI 辅助页 | `PUT /api/larp/creator/script-versions/{versionId}/roles` |
| 剧情编排页 | `/creator/script-versions/:versionId/plot` | 组织剧情节点和分支图 | 节点画布、节点表单、分支连线、阶段顺序、触发规则说明 | `LOADING` / `EDITING` / `SAVING` / `ERROR` | 入口：版本工作台；出口：线索页、发布页 | `PUT /api/larp/creator/script-versions/{versionId}/plot-graph` |
| 线索编辑页 | `/creator/script-versions/:versionId/clues` | 定义关键线索、可见性与验证规则 | 线索列表、线索表单、揭示阶段、可见性规则、验证规则 | `LOADING` / `EDITING` / `SAVING` / `ERROR` | 入口：版本工作台；出口：剧情页、发布页 | `PUT /api/larp/creator/script-versions/{versionId}/clues` |
| AI 辅助页 | `/creator/script-versions/:versionId/ai-assist` | 用 AI 补写、润色和扩写当前版本内容 | 辅助类型选择、原文输入区、约束设置、建议结果区、风险提示区 | `INIT` / `GENERATING` / `READY` / `ERROR` | 入口：角色页、剧情页、线索页；出口：回写到相应编辑页 | `POST /api/larp/creator/ai-assist/tasks` |
| 发布页 | `/creator/script-versions/:versionId/release` | 提交版本进入发布或可匹配流程 | 当前完成度、发布说明、是否申请匹配、审核状态提示 | `INIT` / `SUBMITTING` / `PENDING_REVIEW` / `RELEASED` / `ERROR` | 入口：版本工作台；出口：剧本总览页 | `POST /api/larp/creator/script-versions/{versionId}/release` |

## 7.3 创作台内部导航建议

本方案建议版本工作台使用固定侧边导航，顺序如下：

1. 版本总览
2. 角色设定
3. 剧情编排
4. 线索定义
5. AI 辅助
6. 发布申请

这样可以与创作流程保持一致：

- 先有角色
- 再有剧情节点和分支
- 再补线索规则
- 再做 AI 辅助润色
- 最后进入发布

## 8. 管理端页面信息架构

## 8.1 管理端主链路

本方案建议的管理端主链路如下：

`审核队列 -> 审核详情 -> 风险事件列表 -> 会话详情`

## 8.2 页面清单

| 页面 | 本方案建议路由 | 页面目标 | 核心信息块 | 主要状态 | 主要入口 / 出口 | 主接口 |
| --- | --- | --- | --- | --- | --- | --- |
| 审核队列页 | `/admin/review-queue` | 统一查看待治理剧本版本 | 队列表格、状态筛选、关键字筛选、创作者筛选 | `LOADING` / `READY` / `EMPTY` / `ERROR` | 入口：登录页；出口：审核详情页 | `GET /api/larp/admin/scripts/review-queue` |
| 审核详情页 | `/admin/scripts/:scriptId/review` | 审核单个剧本版本并提交结果 | 剧本主信息、版本信息、审核结论输入、审核说明 | `LOADING` / `READY` / `SUBMITTING` / `ERROR` | 入口：审核队列页；出口：审核队列页 | `POST /api/larp/admin/scripts/{scriptId}/review-decisions` |
| 风险事件页 | `/admin/risk-events` | 查看局内 AI 风险与异常事件 | 风险列表、风险类型筛选、剧本筛选、会话跳转入口 | `LOADING` / `READY` / `EMPTY` / `ERROR` | 入口：管理首页或审核页；出口：会话详情页 | `GET /api/larp/admin/sessions/risk-events` |
| 会话详情页 | `/admin/sessions/:sessionId` | 查看指定会话的当前状态与最近事件 | 会话摘要、当前阶段、风险摘要、最近事件列表 | `LOADING` / `READY` / `ERROR` | 入口：风险事件页；出口：风险事件页 | `GET /api/larp/admin/sessions/{sessionId}` |

说明：

- 当前材料未确认更细的管理员权限分层，因此管理端首页是否独立存在：待确认
- 本轮不设计强制终止房间、强制结算等高风险操作页

## 9. 页面状态模型

## 9.1 通用页面状态

本方案建议所有主页面至少统一支持以下基础状态：

| 状态 | 含义 |
| --- | --- |
| `LOADING` | 首次加载中 |
| `READY` | 数据加载完成 |
| `EMPTY` | 当前无数据 |
| `ERROR` | 请求失败或权限异常 |
| `UNAUTHORIZED` | 未登录或角色无权访问 |

## 9.2 业务特定状态

| 页面域 | 关键状态 | 依据 |
| --- | --- | --- |
| 匹配页 | `PENDING_MATCH` / `CANDIDATE_READY` / `MATCHED` / `FAILED` / `CANCELLED` | [api_contract.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/api_contract.md) |
| 房间与会话页 | `PREPARE` / `PLAYING` / `SETTLING` / `FINISHED` | [api_contract.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/api_contract.md) |
| 创作页 | `EDITING` / `SAVING` / `GENERATING` / `PENDING_REVIEW` / `RELEASED` | 基于创作流程和发布接口，本方案建议 |
| 管理页 | `READY` / `SUBMITTING` / `REVIEW_DONE` | 基于审核与查询接口，本方案建议 |

## 10. 路由流转与交互入口

## 10.1 玩家端流转

| 当前页 | 触发动作 | 下一页 |
| --- | --- | --- |
| 首页 | 点击“开始游玩” | `/player/lobby` |
| 玩家大厅 | 点击剧本卡片 | `/player/scripts/:scriptId` |
| 剧本详情 | 点击“开始匹配” | `/player/matching/:ticketId` |
| 匹配页 | 成局成功 | `/player/rooms/:roomId/opening` |
| 开局页 | 点击“进入剧情” | `/player/sessions/:sessionId` |
| 剧本房间 | 达成结束条件 | `/player/sessions/:sessionId/settlement` |
| 结算页 | 点击“返回大厅” | `/player/lobby` |

## 10.2 创作端流转

| 当前页 | 触发动作 | 下一页 |
| --- | --- | --- |
| 创作台首页 | 点击“新建剧本” | `/creator/scripts/new` |
| 创作台首页 | 点击某剧本 | `/creator/scripts/:scriptId` |
| 剧本总览页 | 点击“进入当前版本” | `/creator/script-versions/:versionId/overview` |
| 版本总览页 | 点击侧边导航 | `/creator/script-versions/:versionId/roles` 等子页 |
| AI 辅助页 | 采纳建议 | 返回角色 / 剧情 / 线索页 |
| 发布页 | 提交发布 | 返回剧本总览页 |

## 10.3 管理端流转

| 当前页 | 触发动作 | 下一页 |
| --- | --- | --- |
| 审核队列页 | 点击某条审核项 | `/admin/scripts/:scriptId/review` |
| 风险事件页 | 点击会话 | `/admin/sessions/:sessionId` |
| 审核详情页 | 提交审核结果 | `/admin/review-queue` |
| 会话详情页 | 返回列表 | `/admin/risk-events` |

## 11. 路由与接口关系补充说明

## 11.1 前端只调用外部业务接口

根据 [api_contract.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/api_contract.md)，前端页面只应直接调用以下三类接口：

- `/api/larp/player/*`
- `/api/larp/creator/*`
- `/api/larp/admin/*`

以下接口不应由前端直接调用：

- `/internal/ai/*`

原因如下：

- 内部 AI 接口属于 Spring Boot 与 FastAPI 之间的服务调用契约
- 前端页面只应通过业务接口触发 AI 辅助或 NPC 响应

## 11.2 页面与实时通道关系

当前 API 契约已提出局内实时事件推送通道建议：

- `/api/larp/player/sessions/{sessionId}/stream`

因此本方案建议：

- 只有剧本房间页长期订阅实时事件流
- 匹配页是否也需要实时推送而不是轮询：待确认

## 11.3 页面与 Three.js 场景关系

根据开题报告中的“虚拟场景构建”与技术约束 `Vue 3 + Three.js`，本方案建议：

- Three.js 场景优先落在玩家端剧本房间页
- 首页和创作端暂不以 Three.js 为主要承载
- 当前已在玩家局内会话页实现基础轻场景，用于展示阶段氛围、NPC 点位和线索点位
- 是否在创作端加入场景预览页：待确认

## 12. 待确认项

- 前端最终是单应用多角色路由，还是玩家端 / 创作端 / 管理端拆分部署：待确认
- 是否存在统一角色切换页或个人中心页：待确认
- 剧本房间实时通道使用 `SSE` 还是 `WebSocket`：待确认
- 匹配页是否采用轮询、长轮询还是推送更新：待确认
- 创作端是否在 `MVP` 阶段支持场景预览页：待确认
- 虚拟场景构建在 `MVP` 中采用嵌入式基础场景区；独立场景页面和资源编辑仍待确认

## 13. 本轮结论

- 页面树已经覆盖公共入口、玩家端、创作端、管理端四类入口层次
- 路由主链路已经明确：玩家端围绕大厅、匹配、开局、房间、结算流转；创作端围绕剧本、版本、角色、剧情、线索、AI 辅助、发布流转
- 路由与接口关系已经明确：前端仅对接 `/api/larp/player/*`、`/api/larp/creator/*`、`/api/larp/admin/*`，不直连 `/internal/ai/*`
- 该文档已可直接作为后续 Vue 路由设计、页面骨架拆分和前后端联调入口的上游依据
