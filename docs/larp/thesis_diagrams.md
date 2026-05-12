# 论文图表草稿

说明：本文件提供论文第三章、第四章和第六章可用的 Mermaid 图源码。正文中优先使用渲染后的图片，不建议直接粘贴大段代码。

## 1. 系统总体架构图

建议放置：第三章“系统总体设计”。

```mermaid
flowchart LR
  UserCreator[创作者] --> WebCreator[Vue 3 创作者端]
  UserPlayer[玩家] --> WebPlayer[Vue 3 玩家端]
  UserAdmin[管理员] --> WebAdmin[Vue 3 管理端]

  WebCreator --> Gateway[Spring Boot 接口层]
  WebPlayer --> Gateway
  WebAdmin --> Gateway

  Gateway --> LarpService[LARP 业务服务]
  Gateway --> AuthService[认证与权限服务]
  LarpService --> MySQL[(MySQL 业务数据)]
  LarpService --> Redis[(Redis 匹配与运行态)]
  LarpService --> AiBridge[AI 编排调用]

  AiBridge --> FastAPI[FastAPI AI 服务]
  FastAPI --> ModelAdapter[Qwen / Llama / OpenAI 兼容适配]
  FastAPI --> Memory[记忆与一致性校验]
  Memory --> VectorStore[内存向量库 / Milvus Adapter]

  WebPlayer --> ThreeScene[Three.js 基础轻场景]
  WebPlayer --> TTS[Web Speech API]
```

## 2. 核心用例图

建议放置：第三章“需求分析”。

```mermaid
flowchart TB
  Creator((创作者))
  Player((玩家))
  Admin((管理员))

  UC1[创建剧本主档]
  UC2[维护角色 / 剧情 / 线索]
  UC3[AI 可玩性评估]
  UC4[提交发布申请]
  UC5[审核剧本]
  UC6[浏览剧本并匹配]
  UC7[进入房间开局]
  UC8[局内提交动作]
  UC9[AI NPC 回复]
  UC10[查看 Three.js 场景]
  UC11[查看结算结果]
  UC12[查看风险与会话详情]

  Creator --> UC1
  Creator --> UC2
  Creator --> UC3
  Creator --> UC4
  Admin --> UC5
  Admin --> UC12
  Player --> UC6
  Player --> UC7
  Player --> UC8
  Player --> UC10
  Player --> UC11
  UC8 --> UC9
```

## 3. 创作者主流程活动图

建议放置：第四章“创作者模块实现”。

```mermaid
flowchart TD
  Start([开始]) --> CreateScript[填写题材、世界观、人数和时长]
  CreateScript --> InitVersion[创建剧本主档和初始版本]
  InitVersion --> AiDraft[请求 AI 草稿建议]
  AiDraft --> EditPlot[编辑剧情节点与分支]
  EditPlot --> EditRoles[维护玩家角色与 AI NPC]
  EditRoles --> EditClues[维护线索定义]
  EditClues --> Evaluate[执行 AI 可玩性评估]
  Evaluate --> Decision{评估是否 READY}
  Decision -- 是 --> Release[提交发布申请]
  Decision -- 否 --> Revise[根据风险建议调整]
  Revise --> EditPlot
  Release --> AdminReview[管理员审核]
  AdminReview --> End([可匹配发布])
```

## 4. 玩家三人同局时序图

建议放置：第四章“玩家互动模块实现”。

```mermaid
sequenceDiagram
  participant P1 as 玩家 jack
  participant P2 as 玩家 mask
  participant P3 as 玩家 chen
  participant Web as Vue 玩家端
  participant Server as Spring Boot LARP 服务
  participant AI as FastAPI AI 服务
  participant DB as MySQL / Redis

  P1->>Web: 发起匹配
  P2->>Web: 发起匹配
  P3->>Web: 发起匹配
  Web->>Server: POST /match-tickets
  Server->>DB: 写入匹配票据与候选房间
  Server-->>Web: MATCHED + roomId + sessionId

  P1->>Web: 进入开场页
  Web->>Server: GET /rooms/{roomId}/opening
  Server-->>Web: 角色、开场叙事、NPC 摘要

  P1->>Web: 提交调查动作
  Web->>Server: POST /sessions/{sessionId}/actions
  Server->>AI: NPC 响应与一致性校验
  AI-->>Server: 回复、风险、记忆候选
  Server->>DB: 写入时间线、线索变化和记忆
  Server-->>Web: 动作结果、NPC 回复、阶段变化

  Web->>Server: GET /settlement
  Server-->>Web: 结局、阵营结果、角色结果
```

## 5. 玩家运行态状态图

建议放置：第四章“剧情状态维护”。

```mermaid
stateDiagram-v2
  [*] --> PENDING_MATCH: 创建匹配票据
  PENDING_MATCH --> CANDIDATE_READY: 形成候选局
  CANDIDATE_READY --> MATCHED: 三人确认
  MATCHED --> PREPARING: 创建房间和会话
  PREPARING --> PLAYING: 进入开场页
  PLAYING --> STAGE_OPENING: stage-opening
  STAGE_OPENING --> STAGE_INVESTIGATION: 线索或口供推进
  STAGE_INVESTIGATION --> STAGE_CONFRONTATION: 证据闭环
  STAGE_CONFRONTATION --> SETTLING: settlementReady
  SETTLING --> FINISHED: 读取结算

  PENDING_MATCH --> CANCELLED: 玩家取消
  PENDING_MATCH --> FAILED: 超时或人数不足
```

## 6. AI NPC 响应防护链路图

建议放置：第四章“AI 互动与一致性控制”。

```mermaid
flowchart TD
  Action[玩家动作] --> StageCheck[阶段与动作合法性校验]
  StageCheck --> NpcSelect[显式目标 / 关键词相关性选择 NPC]
  NpcSelect --> MemoryLoad[读取热点记忆与剧情摘要]
  MemoryLoad --> AiGenerate[AI 服务生成候选回复]
  AiGenerate --> Consistency[一致性校验]
  Consistency --> Risk{是否存在泄露或冲突}
  Risk -- 是 --> SafeReply[保守回复 / 阻断高风险信息]
  Risk -- 否 --> RoleReply[角色化 NPC 回复]
  SafeReply --> Timeline[写入时间线]
  RoleReply --> Timeline
  Timeline --> MemoryWrite[写入记忆候选]
```

## 7. 测试证据关系图

建议放置：第六章“系统测试”。

```mermaid
flowchart LR
  UnitWeb[Web Vitest] --> Evidence[测试证据集]
  UnitJava[Java 服务测试] --> Evidence
  UnitAI[AI Python unittest] --> Evidence
  BrowserCreator[创作者浏览器截图] --> Evidence
  BrowserPlayer[玩家动作浏览器截图] --> Evidence
  BrowserTTS[TTS API 浏览器验证] --> Evidence
  BrowserThree[Three.js 场景浏览器验证] --> Evidence
  Ending[终局 / 结算证据] --> Evidence
  Latency[本地入口与三人动作采样] --> Evidence
  AiBudget[AI 回复预算采样] --> Evidence
  FourPlayer[四人匹配样例] --> Evidence
  RAG[本地 RAG 演示] --> Evidence

  Evidence --> Thesis[论文第六章测试结果]
  Evidence --> Defense[答辩演示材料]
```

## 8. 部署边界图

建议放置：第五章或第六章“部署与运行环境”。

```mermaid
flowchart TB
  Local[Windows 原生演示环境] --> AI8001[FastAPI 8001]
  Local --> Server7100[Spring Boot 7100]
  Local --> Web7200[Vite Web 7200]
  Local --> MySQLLocal[(MySQL)]
  Local --> RedisLocal[(Redis)]

  Compose[Docker Compose 配置] --> ComposeConfig[配置可解析]
  ComposeConfig -.未完成.-> ComposeE2E[端到端容器联调]

  K8s[Kubernetes] -.未完成.-> K8sDeploy[集群部署验证]
```
