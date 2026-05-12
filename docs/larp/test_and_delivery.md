# 沉浸式国风剧本杀平台测试结果与交付说明（Review）

## 1. 文档说明

- 当前阶段：`Review`
- 依据材料：
  - `docs/larp/non_functional_requirements.md`
  - `docs/larp/architecture.md`
  - 当前实现代码
  - 本轮真实执行命令结果
- 可选参考：
  - `docs/larp/session_state_contracts.md`
  - `docs/larp/project_overview.md`
- 本轮目标：
  - 用真实执行结果更新 LARP MVP 的验证边界
  - 梳理当前可交付的部署方式和演示路径
  - 明确哪些内容仍然只能写成“待确认”
- 本轮边界：
  - 不在没有验证的情况下宣称“全部完成”
  - 不把配置已存在等同于容器已联调
  - 没有证据的性能和部署结果统一写为“待确认”

## 2. 当前可验证范围

结合当前代码与本轮已执行命令，当前能被直接验证的范围主要集中在以下五部分：

- Web 创作者主链路：剧本设定输入、AI 草稿生成、可视化剧情编辑、草稿保存、工作台读回、角色保存、线索保存、发布申请
- Web 玩家主链路：大厅选本、剧本详情、匹配轮询、开场读取、局内互动、结算读取
- Web 管理端主链路：审核队列、审核详情、风险事件、会话详情
- AI 服务接口与记忆主链路：内部鉴权、创作辅助、NPC 响应、记忆写入、一致性校验、模型适配、可配置向量检索适配层
- Java 侧 LARP 业务主链路：创作者、玩家、管理端服务级流程

以下内容目前不应写成“已完成验证”：

- 多人实时互动性能压测：待确认
- `<= 2 秒` 端到端响应目标达成情况：待确认
- Kubernetes 部署闭环：待确认
- Docker Compose 实际容器联调结果：待确认
- Milvus 在真实部署环境中的联调验证：待确认

## 3. 真实验证结果

### 3.1 功能验证结果

| 验证对象 | 命令 | 结果 | 当前结论 |
| --- | --- | --- | --- |
| Web 创作者 / 玩家 / 管理端主链路 | `pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts apps/web-admin/src/larp/__tests__/larp-admin-flow.test.ts` | 通过，`25` 项测试全部通过 | 可以证明三类 Web 主链路页面在当前测试契约下可运行 |
| AI 服务接口、模型适配、记忆主链路、Milvus 适配层、本地 RAG 与延迟采样脚本 | `python -m unittest tests.test_local_latency_report tests.test_local_rag_demo tests.test_milvus_vector_store tests.test_npc_memory_main_flow tests.test_model_config_and_adapter tests.test_ai_service_api tests.test_creator_tool_orchestrator` | 通过，`53` 项测试全部通过 | 可以证明 AI 服务接口、模型适配、热点记忆主链路、可配置 Milvus adapter、本地 RAG 演示脚本和延迟采样脚本的单元契约可运行；不等同于真实 Milvus 服务联调 |
| Java 创作者 / 玩家 / 管理端服务主链路 | `mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpCreatorServiceMainFlowTest,LarpPlayerServiceMainFlowTest,LarpAdminServiceMainFlowTest" test` | 通过，`13` 项测试全部通过 | 可以证明 LARP 业务主链路在当前服务级测试下可运行 |
| Docker Compose 配置解析 | `docker compose -f docker-compose.yml config` | 通过，编排可被 Docker 解析 | 可以证明 Compose 层已包含 AI 服务编排定义，但不等于容器联调已完成 |
| Windows 原生运行入口观察 | `Invoke-WebRequest http://127.0.0.1:8001/docs`、`Invoke-WebRequest http://127.0.0.1:7100/doc.html`、`Invoke-WebRequest http://127.0.0.1:7200` | 均返回 `200` | 可以证明当前机器已存在一条可访问的本机原生联调入口，但不等于本轮已重新启动这些进程 |
| 《灯影旧契》创作者端浏览器取证 | `python tmp\verify_lamp_contract_creator_browser.py` | 通过，生成 `output/browser-lamp-contract-creator/*` 截图与 summary；发布页 AI 评估命中 `READY` | 可以证明创作者端列表、详情、总览、角色、剧情、线索和发布页 AI 评估成功态可浏览 |
| 《灯影旧契》玩家端浏览器动作取证 | `python tmp\verify_lamp_contract_player_browser_actions.py` | 通过，生成 `output/browser-lamp-contract-player-actions/*` 截图与 summary；最新复跑中三名玩家进入 `sessionId=8007` 并提交三类动作 | 可以证明玩家端不只是复用既有局面截图，而是能从浏览器完成真实匹配、入局、提交动作和读取结算 |
| 《灯影旧契》玩家端 TTS API 取证 | `python tmp\verify_lamp_contract_tts_browser.py` | 通过，生成 `output/browser-lamp-contract-tts/*` 截图与 summary；`speakCallCount=3`，`consoleErrors=[]` | 可以证明页面会调用 Web Speech API 完成手动朗读、NPC 回复朗读和新消息自动播报；不等同于人工听音 |
| 《灯影旧契》玩家端 Three.js 场景取证 | `python tmp\verify_lamp_contract_three_scene.py` | 通过，生成 `output/browser-lamp-contract-three-scene/*` 截图与 summary；命中 `Three.js 轻场景`、`WebGL`、动态 NPC、线索点位，`canvasHasNonEmptyPixels=true` | 可以证明玩家会话页已有基础 3D 轻场景承载；不能写成完整高拟真 3D 沉浸空间 |
| 《灯影旧契》终局 / 结算证据脚本 | `node triflow-web/scripts/verify-lamp-contract-ending-evidence.mjs` | 通过，生成 `output/lamp-contract-ending-evidence-result.json`；`status=PASS`、`sessionId=8007`、`runtimeStage=stage-confrontation`、`endingType=真相成立`、`failedChecks=0` | 可以证明创作者剧情图包含 `node-ending/ENDING`，玩家运行态进入 `stage-confrontation` 并通过结算接口完成终局；不能写成 runtime `currentStageId=node-ending` |
| 《灯影旧契》三人动作链路耗时采样 | `node triflow-web/scripts/measure-lamp-contract-action-latency.mjs` | 通过，生成 `output/lamp-contract-action-latency-result.json`；新局 `sessionId=8008`，`3/3` 动作 accepted，动作提交 p50 `3138.29ms`、p95 `5789.39ms` | 可以作为本机 Windows 原生演示环境下的三人同局动作链路样本；不能外推为生产级性能或 `<= 2 秒` 达标 |
| 《夜巡血簿》四人匹配 smoke | `node triflow-web/scripts/run-night-watch-four-player-smoke.mjs` | 通过，生成 `output/night-watch-four-player-smoke-result.json`；`jack/mask/chen/admin` 进入 `roomId=7012/sessionId=8012`，`playerCount=4`、`uniqueRoleCount=4`、匹配耗时 `4605.64ms`、`matchedWithinThreeMinutes=true` | 可以证明单次 4 人样例局可在本机原生环境中成局；不能外推为完整 `4-8 人`区间或稳定平均匹配时长达标 |
| LARP AI 回复预算采样 | `node triflow-web/scripts/measure-larp-ai-response-budget.mjs` | 通过，生成 `output/larp-ai-response-budget-result.json`；`npc/respond` 三个样本 p50 `2811.13ms`、p95 `10200.14ms`、`meetsTwoSecondGoal=false` | 可以证明当前 AI Service 单接口预算已有可观测数据；不能写 `<= 2 秒`目标达成，也不能等同于玩家动作全链路耗时 |

说明：

- Web 与 Java 测试在当前桌面环境中需要脱离沙箱限制重跑后才能获得真实结果
- `docker compose config` 过程中出现 `C:\Users\86186\.docker\config.json` 访问警告，但编排结果仍然成功输出，当前应视为“配置可解析”而不是“容器已成功启动”
- 当前 Windows 环境中，`docker --version` 与 `docker compose version` 可用，但 `docker info` 因 `dockerDesktopLinuxEngine` 管道不可用而失败；与此同时，本机已存在运行中的 AI / Server / Web 原生进程
- AI 服务已新增 `TRIFLOW_VECTOR_STORE_PROVIDER=memory|milvus`、`TRIFLOW_MILVUS_URI` 等配置项；默认 `memory` 保护本地演示链路，切换到 `milvus` 时必须提供真实 URI。
- 本地 RAG 演示已执行 `python scripts\run_local_rag_demo.py`，输出 `output/local-rag-demo-result.json`，结果为 `PASS`，覆盖 `guofeng_knowledge`、`plot_memory`、`redis_hot_memory` 三类证据来源。
- 本机演示延迟采样已执行 `python scripts\measure_local_demo_latency.py --samples 3`，输出 `output/local-demo-latency-result.json`；`ai_consistency_check`、`server_doc`、`web_home` 共 `9/9` 请求成功，整体成功率 `1.0`。
- 《灯影旧契》终局证据脚本已执行，输出 `output/lamp-contract-ending-evidence-result.json`；该证据将“创作者剧情图终局节点”和“玩家运行态结算接口”分开记录，避免把 `node-ending` 误写成玩家 runtime 阶段。
- 《灯影旧契》三人动作链路耗时采样已执行，输出 `output/lamp-contract-action-latency-result.json`；该结果仅表示本机演示链路可采样，且动作提交 p95 超过 `2s`，不能作为响应目标达成证据。
- 《灯影旧契》Three.js 场景浏览器验证已执行，输出 `output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json`；该结果只能证明基础轻场景、NPC/线索点位和 WebGL canvas 可见，不能替代完整 3D 场景系统。
- 《夜巡血簿》四人匹配 smoke 已执行，输出 `output/night-watch-four-player-smoke-result.json`；该结果证明单次 4 人样例局成局、角色唯一和 3 分钟内匹配，但不能替代 6/8 人样本或多轮平均统计。
- LARP AI 回复预算脚本已执行，输出 `output/larp-ai-response-budget-result.json`；该结果将目标定义标记为“待确认：首字时间 / 完整回复 / 动作提交全链路”，当前 `meetsTwoSecondGoal=false`。

### 3.2 Web 主链路覆盖点

本轮已通过的前端测试覆盖以下页面与动作：

- 创作台首页读取剧本列表并进入剧本总览
- 剧本总览页读取版本信息并创建新版本
- 剧本设定输入页提交主档设定
- AI 草稿页生成建议并将草稿应用到剧情编辑
- 可视化剧情页保存剧情节点与主干分支
- 版本总览页读回保存后的节点数、分支数、完成度、最近保存时间
- 角色编辑页保存角色草稿
- 线索编辑页保存线索定义
- 发布申请页提交审核申请
- 玩家会话页读取 `SessionContextVO` 与 `SessionTimelineItemVO`
- 玩家会话页渲染 Three.js 基础轻场景，展示当前阶段、NPC 点位和线索点位
- 玩家提交动作后收到 NPC 回复、阶段推进、线索变化和记忆写入结果
- 玩家结算页读取 `SessionSettlementVO`
- 管理端审核队列页读取待审核剧本并跳转审核详情
- 管理端提交审核决策后返回审核队列
- 管理端风险事件页跳转会话详情页
- 管理端会话详情页读取当前阶段、风险摘要和最近事件

### 3.3 AI 服务验证覆盖点

本轮已通过的 AI 服务测试覆盖以下能力：

- 未携带内部令牌时拒绝访问内部接口
- 创作辅助接口返回 `requestId`、`suggestions`、`riskFlag`、`confidenceLevel`
- NPC 响应接口返回回复文本、证据引用、记忆候选与风险标记
- 记忆写入接口返回 `memoryId` 与写入结果
- 一致性校验接口可阻断已结束会话的非法回复
- `qwen`、`llama`、OpenAI 兼容适配器的模型配置切换
- NPC 互动流程可复用前序回合生成的热点记忆
- 隐藏线索泄露会被一致性校验拦截
- `pymilvus` adapter 的集合创建、向量写入、metadata 过滤检索和非破坏性操作约束已由单元测试覆盖
- 本地 RAG 演示脚本可在无 Milvus 服务、无外部模型的情况下产出证据 JSON，适合答辩现场展示“检索增强链路”的最小闭环
- 本机延迟采样脚本可在当前 Windows 原生运行环境下采样 `8001/7100/7200` 三个演示入口，适合论文第六章补充本地基础响应时间表

### 3.4 Java 服务验证覆盖点

本轮已通过的 Java 测试覆盖以下能力：

- 创作者主链路的剧本创建、版本工作台、草稿保存
- 玩家主链路的大厅选本、匹配成功/失败、开场上下文、局内动作、记忆写入和时间线推进
- 四人《夜巡血簿》样例局的匹配成局、同房间同会话、四个玩家角色唯一分配和持久化剧本开场数据读取
- 管理端主链路的审核队列、审核决策、风险事件和会话详情

### 3.5 Windows 原生运行观察

本轮额外核实到以下真实状态：

- `127.0.0.1:8001` 对应进程为：

```text
"E:\Developer\miniconda3\envs\triflow-ai-service\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

- `127.0.0.1:7100` 对应进程为 `java.exe`，主类为 `com.glowxq.triflow.base.BaseApplication`
- `127.0.0.1:7200` 对应进程为 `node.exe`，命令行对应 Vite development server
- 本机 MySQL 可使用 `root / 1234` 成功执行 `SHOW DATABASES;`
- 本机 Redis `6379` 返回 `PONG`

这组结果说明：

- 即使 Docker Desktop 当前不可用，Windows 机器上仍然存在一条可访问的原生运行路径
- 这条原生路径适合继续做本机联调与答辩演示准备
- 但由于本轮没有从零重新启动这些原生进程，所以仍不应写成“原生启动脚本已完全验证”

### 3.6 2026-04-19 增量浏览器验证

本轮从救援摘要恢复后，继续验证《灯影旧契》创作者端页面：

- 端口状态：`7100` 后端、`7200` 前端、`8001` AI service 均在监听；对应进程分别为 `java.exe`、`node.exe`、`python.exe`。
- 新增临时脚本：`tmp/verify_lamp_contract_creator_browser.py`。
- 输出证据：`output/browser-lamp-contract-creator/creator-browser-verification-summary.json`、`scripts.png`、`script-detail.png`、`overview.png`、`roles.png`、`plot.png`、`clues.png`、`release-evaluation.png`。
- 覆盖页面：创作台列表、剧本详情、版本总览、角色设定、剧情编排、线索定义、发布申请。
- 角色页验证点：`沈砚`、`陆青瓷`、`韩知微` 为玩家角色；`更夫阿戚`、`小掌柜周循` 已在浏览器表单中归一显示为 `AI_NPC`，页面统计为 `当前 AI NPC：2 位`。
- 剧情页验证点：`node-ending` 以 `结局` 类型展示，终局分支文案包含“正确指出陆青瓷藏契”。
- 线索页验证点：`错置灯牌`、`账册第七页撕痕`、`旧契残页`、`安神散药包`、`三更口供` 均从表单值读回。
- 发布页验证点：页面可进入，点击 `先做 AI 评估` 后成功渲染 `READY`、`主档边界`、`玩家角色`、`AI NPC 职责`，本次已记录成功态截图。

同日继续验证《灯影旧契》玩家端真实动作和 TTS：

- 玩家端真实动作脚本：`python tmp\verify_lamp_contract_player_browser_actions.py`。
- 输出证据：`output/browser-lamp-contract-player-actions/player-browser-actions-summary.json`、`jack-after-action.png`、`mask-after-action.png`、`chen-after-action.png`、`jack-settlement.png`。
- 覆盖点：`jack/mask/chen` 浏览器登录、清除旧入口、打开剧本详情、发起匹配、进入同一 `sessionId=8007`、提交 `调查`/`说话`/`使用线索` 三类动作、读取结算页。
- 终局 / 结算补充证据：`node triflow-web/scripts/verify-lamp-contract-ending-evidence.mjs`，输出 `output/lamp-contract-ending-evidence-result.json`；结论为 `PASS`，运行态阶段为 `stage-confrontation`，结算为 `真相成立`，创作者剧情图中存在 `node-ending/ENDING`。
- 三人动作链路耗时采样：`node triflow-web/scripts/measure-lamp-contract-action-latency.mjs`，输出 `output/lamp-contract-action-latency-result.json`；新局 `sessionId=8008`，匹配耗时 `4653.66ms`，完整采样流耗时 `17183.88ms`，三次动作提交均 accepted。
- 四人匹配 smoke：`node triflow-web/scripts/run-night-watch-four-player-smoke.mjs`，输出 `output/night-watch-four-player-smoke-result.json`；`jack/mask/chen/admin` 进入同一 `roomId=7012/sessionId=8012`，角色分别为 `裴砚书/沈观澜/谢清词/陆沉舟`，匹配耗时 `4605.64ms`。
- TTS 验证脚本：`python tmp\verify_lamp_contract_tts_browser.py`。
- TTS 输出证据：`output/browser-lamp-contract-tts/tts-browser-verification-summary.json`、`jack-tts-enabled.png`。
- TTS 覆盖点：`朗读全部`、本人提交动作后的 NPC 回复朗读、其他玩家新消息到达后的自动播报，`speakCallCount=3`，`consoleErrors=[]`。
- 验证边界：TTS 是 Web Speech API 调用验证，无法替代人工听音确认。
- 终局边界：`node-ending` 是创作者剧情图节点；玩家 runtime 当前可验证的是 `stage-confrontation + settlement`，不应写成 runtime `currentStageId=node-ending`。
- Three.js 场景脚本：`python tmp\verify_lamp_contract_three_scene.py`。
- Three.js 输出证据：`output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json`、`session-three-scene.png`。
- Three.js 覆盖点：玩家会话页右侧渲染 `Three.js 轻场景`，浏览器文本命中 `更夫阿戚`、`小掌柜周循`、`旧契残页`，summary 记录 `canvasHasNonEmptyPixels=true`、`consoleErrors=[]`。
- Three.js 验证边界：当前是基础轻场景承载和点位表达，不是完整高拟真 3D 空间、场景资产编辑器或多人实时空间同步。

## 4. 性能验证现状

### 4.1 已有依据

根据 `docs/larp/non_functional_requirements.md`，当前最明确的非功能目标包括：

- 交互响应目标应尽量接近 `<= 2 秒`
- 需要支撑多人互动可用性
- 需要控制长剧本下的剧情一致性
- 需要控制国风语义错误与 AI 幻觉

### 4.2 本轮真实结论

本轮已有足够证据证明主链路逻辑可运行，但当前“性能验证”仍只能写成以下状态：

- 自动化测试可以证明主链路结构和接口契约可运行
- 本机演示延迟采样结果可证明当前 Windows 原生运行环境下 `8001/7100/7200` 三个演示入口可访问，采样成功率为 `100%`
- 《灯影旧契》三人动作链路已完成本机耗时采样，证明本机演示链路可观测，但样本规模和环境不足以支撑生产级性能结论
- AI Service `npc/respond` 已完成三样本预算采样，p95 超过 `2s`，不能作为响应目标达成证据
- 《夜巡血簿》四人匹配已完成单次本机 smoke，证明 4 人样例局可成局并可观测匹配耗时；样本规模不足以支撑完整 `4-8 人`区间或稳定平均值结论
- 尚无足够证据证明真实部署下达到 `<= 2 秒` 响应目标
- 尚无足够证据证明多人互动并发能力达到预期
- 尚无足够证据证明真实 Milvus 服务联调和检索链路性能验证已完成

本机演示采样结果：

| 端点 | 样本数 | 成功率 | p50 | p95 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `ai_consistency_check` | `3` | `1.0` | `17.95ms` | `492.68ms` | FastAPI 一致性校验接口，不调用外部模型 |
| `ai_npc_respond_budget` | `3` | `1.0` | `2811.13ms` | `10200.14ms` | FastAPI `npc/respond` 完整回复 HTTP 往返；目标定义仍需拆分首字/完整回复/全链路 |
| `server_doc` | `3` | `1.0` | `21.6ms` | `53.97ms` | Spring Boot 文档页 |
| `web_home` | `3` | `1.0` | `63.11ms` | `180.16ms` | Vite Web 首页 |
| `lamp_contract_action_submit` | `3` | `1.0` | `3138.29ms` | `5789.39ms` | 三名玩家依次提交 `调查` / `说话` / `使用线索`，包含 NPC 回复生成和阶段推进 |
| `night_watch_four_player_match` | `1` | `1.0` | `4605.64ms` | `4605.64ms` | 四名账号进入《夜巡血簿》同一房间和会话，角色唯一；仅为单次样本 |

输出证据：`output/local-demo-latency-result.json`、`output/larp-ai-response-budget-result.json`、`output/lamp-contract-action-latency-result.json`、`output/night-watch-four-player-smoke-result.json`。

### 4.3 当前性能验证缺口

后续若进入更完整的 `Test` 阶段，建议至少补齐以下验证项：

- Web 主链路端到端演示录屏与操作耗时记录
- AI 服务 `creator-assist` / `npc/respond` 的单接口响应时间采样
- 多玩家会话场景的并发压测口径
- Docker Compose 实际启动后的服务健康检查结果

## 5. 当前可执行部署方式

### 5.1 结论先行

当前仓库中可直接依据脚本或编排文件执行的部署方式有两类：

- `Docker Compose` 多容器部署
- `All-in-One Docker` 单容器体验部署

当前未在仓库内发现可直接执行的以下部署资产：

- Kubernetes 编排文件：待确认
- Milvus 独立部署清单：待确认
- Milvus 真实向量服务接入当前 Compose：待确认

### 5.2 Docker Compose 部署步骤

适用场景：

- 本地联调
- 教学演示
- 拆分查看 MySQL / Redis / MinIO / AI Service / Server / Web 日志

执行步骤：

1. 在项目根目录准备环境变量文件：

```bash
cp .env.example .env
```

2. 启动服务：

```bash
./deploy.sh start
```

3. 查看运行状态：

```bash
./deploy.sh status
```

4. 查看日志：

```bash
./deploy.sh logs
./deploy.sh logs ai-service
./deploy.sh logs server
./deploy.sh logs web
```

5. 停止服务：

```bash
./deploy.sh stop
```

当前脚本与编排定义的主要服务：

- MySQL 8.0
- Redis 7
- MinIO
- FastAPI AI Service
- Spring Boot Server
- Vue Web Admin

当前默认访问地址：

- Web 管理端：`http://localhost:7200`
- Spring Boot API：`http://localhost:7100`
- AI Service：`http://localhost:8001`
- API 文档：`http://localhost:7100/doc.html`
- MinIO 控制台：`http://localhost:9001`

说明：

- 本轮只验证了 Compose 编排可被解析
- AI Service 是否在实际容器启动后健康通过并被 Spring Boot 成功调用，仍需后续联调验证

### 5.3 All-in-One 部署步骤

适用场景：

- 单机快速体验
- 论文演示或课堂展示
- 尽量减少环境准备成本

执行步骤：

```bash
./deploy-all-in-one.sh start
```

常用管理命令：

```bash
./deploy-all-in-one.sh status
./deploy-all-in-one.sh logs
./deploy-all-in-one.sh stop
```

当前默认访问地址：

- Web 管理端：`http://localhost:7200`
- H5：`http://localhost:7200/h5/`
- API：`http://localhost:7200/api/`
- API 文档：`http://localhost:7200/api/doc.html`

说明：

- 当前文档只确认 All-in-One 入口存在
- All-in-One 是否已补齐 AI Service 同步编排：待确认

### 5.4 当前部署风险与影响面说明

以下操作属于高风险或高影响面内容，本轮只说明，不建议在生产数据环境直接执行：

- `./deploy.sh clean`
- `./deploy-all-in-one.sh clean`

风险影响：

- 会删除容器卷数据
- 会清空数据库、Redis 缓存与 MinIO 文件
- 不应在正式演示环境或共享环境直接执行

## 6. AI 服务接入现状

当前 AI 服务代码已存在，并包含以下 FastAPI 内部接口：

- `/internal/ai/creator-assist`
- `/internal/ai/npc/respond`
- `/internal/ai/memory/upsert`
- `/internal/ai/consistency/check`

当前仓库内可直接证明的事实：

- `triflow-ai-service` 具备独立 FastAPI 应用入口
- `requirements.txt` 中包含 `fastapi`、`pydantic`、`uvicorn`
- AI 服务单元测试可以独立运行
- `docker-compose.yml` 已纳入 `ai-service` 服务定义
- Spring Boot 侧已存在 `TRIFLOW_LARP_AI_BASE_URL` 与内部令牌配置入口

当前仍不应写成既定事实的内容：

- AI 服务与 Spring Boot 已在本轮完成端到端容器联调：待确认
- Milvus 已接入真实向量服务：待确认
- AI 服务容器镜像已在本轮完成实际启动验证：待确认

## 7. 演示路径

### 7.1 创作者主链路演示路径

建议按以下顺序演示：

1. 打开 Web 管理端并进入创作入口 `/creator/scripts`
2. 新建剧本 `/creator/scripts/new`
3. 填写剧本标题、题材、世界观、人数范围、预期时长、故事设定
4. 创建后自动进入 AI 草稿页 `/creator/script-versions/{versionId}/ai-assist`
5. 输入生成指令，触发 AI 草稿生成
6. 将 AI 草稿应用到可视化剧情编辑页 `/creator/script-versions/{versionId}/plot`
7. 在剧情节点时间线中调整节点摘要与分支规则
8. 保存剧情草稿
9. 进入版本总览 `/creator/script-versions/{versionId}/overview` 验证节点数、分支数、完成度与最近保存时间
10. 补充角色页 `/roles`、线索页 `/clues`
11. 最后在 `/release` 提交发布申请

### 7.2 玩家主链路演示路径

建议按以下顺序演示：

1. 打开玩家大厅 `/player/lobby`
2. 进入剧本详情 `/player/scripts/{scriptId}`
3. 创建匹配票据并轮询 `/player/matching/{ticketId}`
4. 成局后进入开场页 `/player/rooms/{roomId}/opening`
5. 进入局内会话 `/player/sessions/{sessionId}`
6. 提交一次文本动作并观察 NPC 回复、阶段推进、线索变化和记忆写入
7. 进入结算页 `/player/sessions/{sessionId}/settlement`

### 7.3 管理端演示路径

建议按以下顺序演示：

1. 打开审核队列 `/admin/review-queue`
2. 进入审核详情 `/admin/scripts/{scriptId}/review`
3. 提交审核决策后返回审核队列
4. 打开风险事件页 `/admin/risk-events`
5. 跳转到会话详情 `/admin/sessions/{sessionId}`

## 8. 当前交付判断

### 8.1 可以写入本轮结论的内容

- Web 创作者、玩家、管理端主链路已具备自动化测试支撑
- AI 服务接口层、模型适配与记忆主链路已有真实测试结果
- Java 侧创作者、玩家和管理端服务主链路已有真实测试结果
- Docker Compose 已具备 AI 服务编排定义和配置解析证据
- 玩家会话页已具备 Three.js 基础轻场景浏览器取证
- 论文或答辩展示可以围绕“创作、玩家、治理三条主链路 + AI 约束链路”展开

### 8.2 不能写入本轮结论的内容

- “系统全部完成”：不能写
- “可直接上线”：不能写
- “已达到 `<= 2 秒` 响应目标”：不能写
- “Kubernetes 部署已打通”：不能写
- “Milvus 联调已完成”：不能写
- “Docker Compose 已完成端到端容器联调”：不能写

## 9. 本轮结论

- 当前最扎实的验证结果已经覆盖 Web 创作者、玩家、管理端与 Java 服务主链路，以及 AI 服务单元测试
- 当前最可执行的交付方式仍是 Docker Compose，且 Compose 清单已纳入 AI 服务
- 当前最适合论文展示的内容是“Creator/Player/Admin 主链路闭环、AI 约束设计、状态契约与验证边界”
- 需要继续补齐的内容主要是端到端性能验证、真实容器联调与生产级 Milvus 接入
