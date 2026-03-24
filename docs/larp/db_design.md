# 沉浸式国风剧本杀平台数据库、缓存与向量存储设计

## 1. 文档说明

本文档用于定义沉浸式国风剧本杀平台在 `Plan` 阶段的存储设计边界，覆盖 `MySQL 8.0`、`Redis` 与 `Milvus` 三类存储的职责划分、主链路核心结构、索引方向与生命周期管理方式。

本文档的依据主要来自以下已确认材料：

- 《开题报告 - 副本.docx》中关于 `MySQL 8.0 + Redis + Milvus`、智能匹配、动态剧情推进、记忆增强与长剧本一致性的描述
- [architecture.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/architecture.md)
- [matching_design.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/matching_design.md)
- [plot_state_machine.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/plot_state_machine.md)
- 可选参考：[ai_interaction_and_rag.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/ai_interaction_and_rag.md)

本文档只做存储设计，不生成 migration，不生成 ORM 实体代码。没有依据的内容统一标记为“待确认”。

## 2. 设计目标

本轮存储设计需要满足以下目标：

- 覆盖创作、匹配、开局、互动、结算五段主链路
- 让结构化事实、热状态与语义记忆各归其位，避免职责混乱
- 支撑剧情状态机、分支推进、关键线索记录与上下文回溯
- 支撑多人匹配中的等待策略、回退策略与结果追踪
- 为 AI 互动提供可检索、可约束、可回放的记忆基础

## 3. 存储职责划分总览

| 存储 | 职责定位 | 存储内容 | 是否为事实源 |
| --- | --- | --- | --- |
| MySQL | 结构化业务数据与审计主存储 | 剧本、角色、剧情节点、房间、玩家关系、状态快照、结算记录 | 是 |
| Redis | 热数据、会话态、匹配态、高频读写缓存 | 匹配队列、候选成局、在线态、剧情热状态、短期上下文 | 否 |
| Milvus | 长期语义记忆与知识检索 | 剧情摘要、线索语义片段、角色记忆摘要、国风知识切片 | 否 |

本方案建议的原则如下：

- `MySQL` 保存需要审计、可回放、可纠错的结构化事实
- `Redis` 只保存高频读写和短时失效数据，不承担长期事实存档
- `Milvus` 只保存可供语义检索的向量化内容，不替代结构化状态机

## 4. MySQL 核心表设计

### 4.1 创作域

#### 4.1.1 `script`

本方案建议用于存储剧本主档，承载剧本名称、题材、适玩人数、时长范围、发布状态等主信息。

- 主要职责：作为创作域的根实体，连接版本、角色、剧情与匹配配置
- 关键关系：一对多关联 `script_version`、`script_role`、`plot_node`、`plot_branch`、`plot_clue`
- 建议索引：`(status, updated_at)`、`(theme, publish_status)`、`creator_id`
- 生命周期：长期保留；下线不建议物理删除，应保留审计痕迹

#### 4.1.2 `script_version`

本方案建议用于记录剧本版本快照，支撑创作迭代、回滚和“已开局会话绑定固定版本”的需求。

- 主要职责：冻结某一版剧情结构、角色设定与线索定义
- 关键关系：多对一关联 `script`，一对多关联 `plot_node`、`plot_branch`、`plot_clue`
- 建议索引：`script_id`、`(script_id, version_no)`、`(script_id, status)`
- 生命周期：已发布版本建议长期保留；草稿版本保留策略待确认

#### 4.1.3 `script_role`

本方案建议用于存储剧本角色定义，包括玩家角色与 AI NPC 角色。

- 主要职责：沉淀角色基础设定、阵营、公开信息与私密信息边界
- 关键关系：多对一关联 `script_version`；与房间内角色分配、NPC 绑定相关
- 建议索引：`(script_version_id, role_type)`、`(script_version_id, role_name)`
- 生命周期：跟随剧本版本长期保留

#### 4.1.4 `plot_node`

本方案建议用于表达剧情阶段节点，例如开局节点、调查节点、对话节点、推理节点、结算节点。

- 主要职责：承载剧情状态机中的阶段定义与推进顺序
- 关键关系：多对一关联 `script_version`；与 `plot_branch`、`session_stage_snapshot` 相关
- 建议索引：`(script_version_id, node_type)`、`(script_version_id, stage_order)`
- 生命周期：跟随剧本版本长期保留

#### 4.1.5 `plot_branch`

本方案建议用于定义剧情分支节点和分支触发条件。

- 主要职责：描述可触发、可锁定、可执行、可关闭的剧情分支
- 关键关系：多对一关联 `plot_node` 或 `script_version`
- 建议索引：`(script_version_id, branch_code)`、`(script_version_id, branch_type)`
- 生命周期：跟随剧本版本长期保留

#### 4.1.6 `plot_clue`

本方案建议用于定义关键线索的静态主档。

- 主要职责：存储线索名称、线索类型、触发节点、可见范围和校验信息
- 关键关系：多对一关联 `script_version`，可关联 `plot_node`、`plot_branch`
- 建议索引：`(script_version_id, clue_type)`、`(script_version_id, reveal_stage)`
- 生命周期：跟随剧本版本长期保留

#### 4.1.7 `script_scene`

如果后续需要把虚拟场景资源与剧情节点做显式绑定，本方案建议增加该表。

- 主要职责：管理场景配置、资源地址与可进入条件
- 当前状态：待确认是否在 `MVP` 阶段落表

### 4.2 匹配与房间域

#### 4.2.1 `match_ticket`

本方案建议用于记录玩家一次入队请求，是匹配流程的审计起点。

- 主要职责：记录匹配输入因子、入队时间、等待阶段、取消原因与最终结果
- 关键关系：多对一关联玩家与目标剧本；可与 `match_group_result`、`game_room` 关联
- 建议索引：`player_id`、`(script_id, status)`、`(status, enqueue_time)`、`(wait_stage, enqueue_time)`
- 生命周期：建议保留，用于分析等待时间与匹配质量

#### 4.2.2 `match_group_result`

本方案建议用于记录一次候选成局或最终成局结果。

- 主要职责：沉淀候选成员组合、放宽策略、命中规则与失败原因
- 关键关系：一对多关联 `match_ticket`；成功时可关联 `game_room`
- 建议索引：`(script_id, result_status)`、`created_at`
- 生命周期：建议保留，用于回放匹配策略效果

#### 4.2.3 `game_room`

本方案建议用于表示一次具体开局房间。

- 主要职责：存储房间状态、绑定剧本版本、当前剧情阶段、开局时间与结束时间
- 关键关系：多对一关联 `script_version`；一对多关联 `room_player`、`plot_session`
- 建议索引：`(script_version_id, room_status)`、`(room_status, created_at)`
- 生命周期：开局完成后仍建议保留，用于结算、复盘和论文展示

#### 4.2.4 `room_player`

本方案建议用于记录房间成员与角色分配关系。

- 主要职责：绑定玩家、房间、角色与当前在线状态
- 关键关系：多对一关联 `game_room` 与 `script_role`
- 建议索引：`(room_id, player_id)` 唯一索引、`(room_id, role_id)`、`player_id`
- 生命周期：跟随房间保留

#### 4.2.5 `room_npc_binding`

本方案建议用于记录房间中的 AI NPC 绑定关系。

- 主要职责：将房间上下文、NPC 角色定义与 AI 运行实例关联
- 关键关系：多对一关联 `game_room` 与 `script_role`
- 建议索引：`(room_id, npc_role_id)`、`(room_id, active_status)`
- 生命周期：跟随房间保留

### 4.3 剧情会话域

#### 4.3.1 `plot_session`

本方案建议用于表示一场游戏的剧情会话主档。

- 主要职责：承载会话层状态、当前阶段、当前轮次、绑定剧本版本和房间
- 关键关系：一对一或一对多关联 `game_room`，一对多关联状态快照与事件日志
- 建议索引：`room_id`、`(session_status, updated_at)`、`script_version_id`
- 生命周期：建议长期保留，是局内回放与一致性分析的核心锚点

#### 4.3.2 `session_stage_snapshot`

本方案建议用于保存关键剧情阶段的结构化快照。

- 主要职责：在阶段推进、分支决策、关键线索公开等时点固化状态
- 关键关系：多对一关联 `plot_session`；可关联当前 `plot_node`
- 建议索引：`(session_id, stage_order)`、`(session_id, created_at)`
- 生命周期：建议长期保留；属于剧情回放事实

#### 4.3.3 `session_branch_state`

本方案建议用于保存每个分支在某场会话中的实时状态。

- 主要职责：记录“未激活 / 可触发 / 已锁定 / 已执行 / 已关闭”等状态
- 关键关系：多对一关联 `plot_session` 与 `plot_branch`
- 建议索引：`(session_id, branch_id)` 唯一索引、`(session_id, branch_status)`
- 生命周期：跟随会话长期保留

#### 4.3.4 `session_clue_state`

本方案建议用于保存每条线索在会话中的状态变化。

- 主要职责：记录线索的投放、发现、公开、验证、归档过程
- 关键关系：多对一关联 `plot_session` 与 `plot_clue`
- 建议索引：`(session_id, clue_id)` 唯一索引、`(session_id, clue_status)`、`holder_player_id`
- 生命周期：跟随会话长期保留

#### 4.3.5 `session_event_log`

本方案建议用于记录剧情关键事件，而不是保存全部原始聊天明细。

- 主要职责：沉淀阶段变更、角色行动、分支触发、线索变动、系统裁定等事件
- 关键关系：多对一关联 `plot_session`
- 建议索引：`(session_id, event_type, created_at)`、`(session_id, created_at)`
- 生命周期：建议长期保留；原始对话是否全量保留待确认

#### 4.3.6 `session_settlement`

本方案建议用于记录结算结果。

- 主要职责：保存结局分支、阵营结果、角色完成度和结算摘要
- 关键关系：多对一关联 `plot_session` 与 `game_room`
- 建议索引：`session_id`、`(script_version_id, ending_type)`
- 生命周期：建议长期保留

### 4.4 MySQL 关系总结

主链路中的关系可概括为：

- `script -> script_version -> script_role / plot_node / plot_branch / plot_clue`
- `match_ticket -> match_group_result -> game_room`
- `game_room -> room_player / room_npc_binding / plot_session`
- `plot_session -> session_stage_snapshot / session_branch_state / session_clue_state / session_event_log / session_settlement`

这意味着：

- 创作期的定义数据与开局后的会话事实分离存储
- 匹配过程与房间结果分离存储，便于分析等待与成局质量
- AI 读取剧情时，优先读取 `plot_session` 及其派生状态，而不是直接推断原始聊天

## 5. Redis 键空间设计

Redis 只承担高频热状态和短期协同，不作为长期事实源。本方案建议的键空间如下。

### 5.1 匹配相关键空间

#### 5.1.1 `match:queue:{script_id}`

- 用途：保存某剧本下的待匹配队列
- 数据形态：本方案建议使用有序集合，按入队时间或综合优先级排序
- 生命周期：玩家取消、成局、超时失败后移除

#### 5.1.2 `match:ticket:{ticket_id}`

- 用途：缓存单个入队请求的热状态
- 数据形态：本方案建议使用哈希，保存等待阶段、匹配偏好、最近尝试时间
- 生命周期：匹配结束后短时保留；具体 TTL 待确认

#### 5.1.3 `match:candidate:{candidate_id}`

- 用途：缓存候选成局组合及当前确认态
- 数据形态：本方案建议使用哈希或字符串 JSON
- 生命周期：确认成功后删除或降级归档；超时后删除

#### 5.1.4 `match:stage:{script_id}`

- 用途：记录当前剧本匹配池的放宽阶段策略
- 数据形态：本方案建议使用哈希
- 生命周期：短期热数据，可定时刷新

### 5.2 房间与在线态键空间

#### 5.2.1 `room:online:{room_id}`

- 用途：记录房间在线成员与最近心跳
- 数据形态：本方案建议使用哈希或集合
- 生命周期：心跳超时自动剔除；房间结束后删除

#### 5.2.2 `room:presence:{room_id}:{player_id}`

- 用途：记录玩家局内在线态、前后台态与最近活跃时间
- 数据形态：本方案建议使用字符串或哈希
- 生命周期：短期热数据

### 5.3 剧情热状态键空间

#### 5.3.1 `plot:hot:{session_id}`

- 用途：缓存 AI 交互当前最常访问的剧情热状态
- 数据形态：本方案建议使用哈希，包含当前阶段、当前节点、最近公开线索、最近触发分支
- 生命周期：会话结束后可删除；异常恢复时可由 MySQL 重建

#### 5.3.2 `plot:recent:{session_id}`

- 用途：缓存最近若干轮事件摘要
- 数据形态：本方案建议使用列表或流
- 生命周期：窗口型保留，只保留最近 N 条；N 值待确认

#### 5.3.3 `plot:lock:{session_id}`

- 用途：对阶段推进、关键线索写入、分支状态切换做短时并发保护
- 数据形态：本方案建议使用分布式锁键
- 生命周期：极短 TTL，避免死锁

### 5.4 AI 协同键空间

#### 5.4.1 `ai:request:{request_id}`

- 用途：记录单次 AI 请求的处理中状态
- 数据形态：本方案建议使用哈希
- 生命周期：请求结束后短时保留，用于排障

#### 5.4.2 `ai:stream:{session_id}:{request_id}`

- 用途：承载流式返回的中间片段或推送状态
- 数据形态：本方案建议使用流或列表
- 生命周期：输出完成后删除或短时保留

### 5.5 Redis 使用约束

Redis 设计应遵守以下边界：

- 关键事实必须先写 `MySQL` 或至少最终回写 `MySQL`
- `Redis` 中的会话热状态丢失后，应能从 `MySQL` 快照和事件日志重建
- 匹配中的排队、候选、确认过程允许使用 `Redis` 加速，但成局结果必须落 `MySQL`

## 6. Milvus 集合结构设计

Milvus 主要承担长期语义检索和知识增强，不承担结构化状态机。集合名称为本方案建议。

### 6.1 `script_setting_collection`

- 内容来源：剧本世界观、背景设定、时代信息、角色关系摘要
- 检索用途：回答“设定内事实”问题，约束 NPC 不越界编造
- 建议元数据：`script_id`、`script_version_id`、`world_type`、`section_type`、`visibility_scope`
- 生命周期：跟随剧本版本保留；版本切换后按版本隔离

### 6.2 `culture_knowledge_collection`

- 内容来源：国风文化知识、礼制称谓、器物制度、历史风俗等知识切片
- 检索用途：减少国风语义错误与文化幻觉
- 建议元数据：`knowledge_domain`、`dynasty_tag`、`confidence_level`、`source_type`
- 生命周期：作为通用知识库长期保留；知识来源治理方式待确认

### 6.3 `plot_memory_collection`

- 内容来源：阶段快照摘要、关键事件摘要、阶段结论摘要
- 检索用途：长剧本上下文回溯、阶段一致性核对、AI 回答补充
- 建议元数据：`session_id`、`script_id`、`script_version_id`、`stage_id`、`round_no`、`memory_type`
- 生命周期：建议跟随会话长期保留；可只保留摘要，不保留全部原始文本

### 6.4 `clue_memory_collection`

- 内容来源：线索定义、线索发现摘要、线索公开摘要、线索验证摘要
- 检索用途：回答线索相关问题、避免 AI 漏掉已公开关键事实
- 建议元数据：`session_id`、`clue_id`、`clue_status`、`holder_scope`、`branch_scope`
- 生命周期：建议跟随会话保留至归档

### 6.5 `role_memory_collection`

- 内容来源：角色互动摘要、角色立场变化、已知关系变更、NPC 历史回应摘要
- 检索用途：支撑 NPC 保持角色稳定性与人物关系一致性
- 建议元数据：`session_id`、`role_id`、`speaker_type`、`relation_scope`、`memory_priority`
- 生命周期：跟随会话保留；摘要粒度待确认

### 6.6 Milvus 使用约束

Milvus 设计应遵守以下边界：

- 向量检索结果只能作为生成参考，不能直接替代结构化事实判断
- 会影响剧情推进的最终事实，应回到 `MySQL` 状态判断
- 检索时应先做结构化过滤，再做向量相似度召回，避免跨剧本、跨会话串扰
- 向量模型、重排模型和切片粒度目前均为待确认

## 7. 索引与检索设计建议

### 7.1 MySQL 索引方向

本方案建议优先围绕主链路查询建立组合索引：

- 创作侧：`script_id + status`、`script_version_id + stage_order`
- 匹配侧：`status + enqueue_time`、`script_id + result_status`
- 房间侧：`room_id + player_id`、`room_status + created_at`
- 会话侧：`session_id + stage_order`、`session_id + branch_status`、`session_id + clue_status`
- 审计侧：`session_id + created_at`、`event_type + created_at`

索引原则如下：

- 先服务 `MVP` 主查询，再考虑全文化或复杂分析索引
- 高更新频率表避免过多冗余索引
- 事件日志类表按会话和时间排序优先

### 7.2 Redis 结构选择方向

本方案建议：

- 队列型场景优先使用 `Sorted Set`
- 单实体热状态优先使用 `Hash`
- 最近窗口事件优先使用 `List` 或 `Stream`
- 短时互斥优先使用带过期时间的锁键

### 7.3 Milvus 检索方向

本方案建议：

- 先按 `script_id / script_version_id / session_id / role_id` 做元数据过滤
- 再按用户问题类型选择不同集合召回
- 对文化知识检索和剧情记忆检索分开建集合，减少语义污染

是否需要按剧本或会话做物理分区，当前为待确认。

## 8. 生命周期与冷热分层

### 8.1 长期事实层

长期事实层由 `MySQL` 承担，包含：

- 剧本主档与版本
- 角色、节点、分支、线索定义
- 匹配结果、房间结果、会话结果
- 阶段快照、分支状态、线索状态、结算结果

### 8.2 热状态层

热状态层由 `Redis` 承担，包含：

- 匹配排队与候选成局
- 房间在线态
- 剧情当前热窗口
- AI 请求中间态

这部分数据允许过期和重建，但需要明确 TTL。具体保留时长目前为待确认。

### 8.3 长期语义层

长期语义层由 `Milvus` 承担，包含：

- 剧本设定语义切片
- 国风知识切片
- 会话阶段摘要
- 角色记忆摘要
- 线索语义摘要

这部分数据建议保存“摘要与检索片段”，不建议无差别保存全部原始聊天。

## 9. 存储边界与一致性规则

为了保证长剧本逻辑一致性，本方案建议遵守以下规则：

- 剧情推进以 `MySQL` 中的结构化状态为准，不能只依赖向量检索结果
- 每次阶段推进、分支锁定、关键线索状态变化后，都应写入 `session_stage_snapshot` 或相关状态表
- `Redis` 中的热状态更新后，关键结果需要异步或同步回写 `MySQL`
- 写入 `Milvus` 的内容优先使用摘要化后的事件与状态，而不是未经筛选的原始长对话
- AI 在生成回复前，应先读取结构化硬状态，再读取 `Redis` 热上下文，最后再做 `Milvus` 召回

## 10. 待确认项

以下内容在当前依据材料中没有精确结论，需后续确认：

- `MVP` 阶段是否落表 `script_scene`
- 原始聊天记录是否全量入库，以及保存时长
- `Redis` 各类键的精确 TTL 和清理策略
- `Milvus` 的 embedding 模型、rerank 模型与切片长度
- 文化知识库是否完全落在 `Milvus`，还是需要补充结构化知识表
- 是否需要为论文展示单独增加演示数据归档表

## 11. 本轮结论

基于当前架构、匹配与剧情状态设计，本轮存储方案的核心结论如下：

- `MySQL` 负责结构化事实和可审计回放，是主链路事实源
- `Redis` 负责匹配、在线和剧情热状态，是高频协同层
- `Milvus` 负责长期语义检索与文化知识增强，是 AI 记忆增强层
- 三者分工后，可以同时支撑创作、匹配、动态剧情推进和 AI 互动四条主链路

该方案已能作为后续数据库详细设计、缓存实现与 AI 检索实现的上游依据，但具体字段、TTL 和向量参数仍需在后续阶段细化。
