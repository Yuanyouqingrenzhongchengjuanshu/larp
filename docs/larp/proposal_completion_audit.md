# 开题报告要求与项目完成情况审计

## 1. 审计结论

本审计依据 `开题报告 - 副本.docx`、`docs/larp/requirements_from_proposal.md`、源码现状和已记录的验证材料完成。开题报告中的要求按严格口径处理，不把“已有方案文档”视为“已实现”，不把“配置存在”视为“部署已打通”，不把“浏览器 API 调用”视为“人工听音通过”。

当前项目已经完成并验证了 MVP 主业务闭环：

- 创作者可以创建剧本、维护角色、剧情节点、线索并触发 AI 可玩性评估。
- 玩家可以选本、三人匹配、四人样例局匹配、开局、局内提交动作、触发 AI NPC 回复、推进剧情并查看结算。
- 管理端具备审核、风险事件和会话详情等支撑能力。
- Spring Boot、FastAPI、Vue 3、Three.js、MySQL、Redis、Docker Compose 等主体工程基础已经具备。

但如果按开题报告“硬性规定”逐条审核，仍不能写成“全部完成”。主要缺口集中在：

- Three.js 基础轻场景已接入玩家会话页并通过浏览器取证；但不能写成高拟真完整 3D 沉浸空间。
- 真实 Milvus 服务联调 / 国风知识图谱 / 生产级 RAG 未打通；但 AI 服务已补齐可配置 `pymilvus` adapter 与单元测试。
- `<= 2 秒` 响应目标、流式传输、模型量化、高并发没有实测闭环。
- Beta 分布等待耐心模型没有落地为匹配算法。
- Kubernetes 部署清单缺失。
- 多模态分镜/立绘/背景音效、NPC 社会关系网络等创新点仍未实现。
- A/B Testing、算法评估、用户体验评估和性能测试材料仍不足。

因此，当前状态适合进入“论文资料冻结和缺口补齐”阶段，不适合直接写“系统全部实现并达到开题报告全部指标”。

## 2. 功能硬要求对照

| 开题报告要求 | 当前状态 | 证据 | 审计判断 | 未完成部分怎么做 |
| --- | --- | --- | --- | --- |
| 主题为“沉浸式国风剧本杀平台” | 已围绕 LARP、国风样例、创作者/玩家/AI NPC 主链路展开 | `docs/larp/demo_script_three_player_lamp_contract.md`、`docs/larp/demo_runs/2026-04-17-creator-to-player-demo.md` | 达标 | 论文中以《灯影旧契》作为国风样例支撑，不要泛化为海量剧本库 |
| 连接剧本创作者、玩家与虚拟角色 | 创作者端、玩家端、AI NPC 链路均已实现；管理员作为支撑角色 | `triflow-web/apps/web-admin/src/views/larp`、`triflow-server/business/larp-business` | 达标 | 论文角色章节明确三类核心角色，管理员写为支撑角色 |
| 剧本可视化创作 | 已有主档、角色、剧情节点画布、线索、发布页；浏览器已取证 | `output/browser-lamp-contract-creator/creator-browser-verification-summary.json` | 达标 | 论文中用“节点画布/结构化编排”表述，不写成专业 3D 分镜工具 |
| AI 辅助降低创作门槛、人机共创 | 已有创作者 AI 辅助、发布前 AI 可玩性评估，成功态已浏览器验证 | `triflow-ai-service/app/services/creator_assist_service.py`、`output/browser-lamp-contract-creator/release-evaluation.png` | 基本达标 | 不要写“全自动生成完整剧本”；写“辅助生成、补全、评估和建议” |
| 剧本内容自动化生成 | 当前更接近“辅助生成候选内容”，不是全链路自动剧本生成 | `docs/larp/mvp_scope.md` 已将全自动生成列为当前不做项 | 部分达标 | 若硬补：增加“一键生成剧本草稿”受控流程，至少生成主档、角色、节点、线索草稿并可人工采纳 |
| 国风 AI 角色互动 | 玩家局内可触发剧本内 NPC 回复，动态 NPC 已验证 | `output/browser-lamp-contract-player-actions/player-browser-actions-summary.json`、`docs/larp/feedback_tracking.md` | 基本达标 | 继续补录更多自由输入样例，证明不是固定脚本回复 |
| 智能组队匹配 | 已有匹配票据、候选成局、三人同局验证和四人《夜巡血簿》样例局验证 | `tmp/verify_lamp_contract_player_browser_actions.py`、`output/night-watch-four-player-smoke-result.json`、`LarpPlayerServicePersistenceTest`、`LarpPlayerServiceImpl.java` | 部分达标 | 已补 4 人样例证据；仍缺 Beta 等待耐心模型、匹配质量评分和 6/8 人样本 |
| 动态剧情推演 | 已能从开场推进到调查、对质并进入结算；线索和记忆会写入；终局证据脚本已区分创作者 `node-ending/ENDING` 与玩家 `stage-confrontation + settlement` | `output/lamp-contract-player-smoke-result.json`、`output/browser-lamp-contract-player-actions/player-browser-actions-summary.json`、`output/lamp-contract-ending-evidence-result.json` | 基本达标 | 严格边界是玩家运行态不会单独进入 `node-ending`；论文中只能写“创作者剧情图存在终局节点，玩家端通过结算接口完成终局” |
| 虚拟场景构建 | 已在玩家会话页接入 Three.js 基础轻场景，展示当前阶段、NPC 点位、线索点位和阶段氛围；卡片已改为跟随系统 `--larp-*` 主题变量，内层保留 WebGL 场景窗口 | `triflow-web/apps/web-admin/src/views/larp/player/session/components/session-immersive-scene.vue`、`output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json`，浏览器验证 `canvasHasNonEmptyPixels=true` | 基本达标 | 论文中写“基础 3D 轻场景承载”，不要写成完整高拟真沉浸空间、可编辑 3D 场景或图片生成模型已接入 |
| 沉浸式交互 | 局内对话、线索、角色信息、TTS API 已验证 | `output/browser-lamp-contract-tts/tts-browser-verification-summary.json` | 部分达标 | 需人工听音录屏；若按开题“多人实时语音互动”要求，需要补真正语音输入/实时音频链路，否则论文中写“文本为主、TTS 增强” |
| 结算收束 | 结算页已验证，阵营和角色结果可读 | `output/browser-lamp-contract-player-actions/jack-settlement.png` | 达标 | 论文中作为完整闭环结尾展示 |

## 3. 关键问题与工程约束对照

| 开题报告关键问题 | 当前实现 | 审计判断 | 缺口补救 |
| --- | --- | --- | --- |
| 文化语义流失与 AI 幻觉，要求 RAG 挂载国风文化知识图谱 | 已有记忆写入、检索服务、保守回答、一致性校验；已新增 `pymilvus` adapter、配置工厂、默认内存/真实 Milvus 切换、单元测试和本地 RAG 演示脚本；本地演示已输出 `output/local-rag-demo-result.json`，覆盖 `guofeng_knowledge`、`plot_memory`、`redis_hot_memory` | 本地演示达标 | 论文现阶段写“已实现本地可演示的 RAG 证据链路和可切换向量检索适配层”；不要写“生产级 RAG 已完成” |
| AI 响应实时性，目标 `<= 2 秒` | 已有本机基础入口延迟采样、《灯影旧契》三人动作链路采样和 AI Service 预算采样；动作提交 p50 `3138.29ms`、p95 `5789.39ms`，`npc/respond` p50 `2811.13ms`、p95 `10200.14ms`，均不能证明 `<= 2 秒` 达标 | 未达标 | 论文可写本地演示采样结果，但不能写响应目标达成；后续若要达标，需要补流式首包时间、NPC 响应优化或更小模型/缓存策略 |
| 模型量化和流式传输 | 有模型适配器和前端 stream API 路径定义，但未见真实 SSE/WebSocket 互动流；无量化配置或实测 | 未达标 | 实现最小 SSE：FastAPI `/npc/respond/stream` + Spring 转发 + 前端消费；量化可用 Ollama/Qwen 本地量化模型配置和测试说明支撑 |
| 匹配精准度与效率平衡，提到 Beta 分布等待耐心值 | 当前按剧本队列进行排队、候选、成局；2026-04-19 已回退兴趣标签/游戏偏好分池，未见 Beta 分布公式或耐心预测模型 | 部分达标 | 若后续恢复智能匹配，需单独增加等待耐心评分：输入等待时长、经验等级、角色偏好，输出放宽阈值；加单元测试和一页算法说明 |
| 长剧本剧情一致性，要求向量数据库存储剧情状态树和全局剧情状态机 | 当前有剧情节点、分支、线索、运行态快照、记忆写入、内存检索、本地 RAG 演示和可配置 Milvus adapter；真实 Milvus 服务和完整状态树持久化仍未打通 | 本地演示达标 | 补 `stage -> branch -> clue -> memory` 的状态机图、终局节点测试；生产级 Milvus 可作为后续扩展 |
| 多人实时互动与高并发 | 已验证三人同局、三人动作提交耗时采样和单次 4 人《夜巡血簿》成局；未做 3/6/9 用户并发压测 | 部分达标 | 当前只能写“三人同局和四人样例局本地演示可运行并可采样”；高并发仍需 3/6/9 用户脚本记录成功率和响应时间 |

## 4. 技术路线对照

| 开题报告技术路线 | 当前状态 | 审计判断 | 补救方式 |
| --- | --- | --- | --- |
| Java + Spring Boot 3.0 | 后端 Spring Boot 项目已存在，LARP 业务主链路测试通过 | 达标 | 论文写业务服务层、接口层、持久层 |
| Python 3.9+ + FastAPI | `triflow-ai-service` 已提供 FastAPI 内部接口 | 达标 | 论文写 AI 编排服务 |
| Vue 3 | Web 管理端和 LARP 页面基于 Vue 3 | 达标 | 论文写前端实现 |
| Three.js | 已新增 `three` 依赖，并在玩家会话页实现基础 3D 轻场景；浏览器验证命中 `WebGL`、NPC/线索文字和非空 canvas；本轮已补主题兼容和场景细节 | 基本达标 | 后续可增强为可配置场景资产、NPC 位置编排和更高拟真空间；当前只写基础场景承载。图片生成模型不属于当前最低实现方案 |
| MySQL 8.0 | 配置、实体、mapper、SQL 初始化和本机联调均有证据 | 达标 | 论文写关系数据存储 |
| Redis | 运行态、匹配态、AI 记忆基础均有配置和使用证据 | 基本达标 | 论文写热点状态与会话恢复 |
| Milvus 向量数据库 | 已新增真实 `pymilvus` adapter、`InMemoryVectorStore` 默认实现和配置工厂；真实服务 URI/凭据与容器联调仍待确认 | 部分达标 | 演示环境切换 `TRIFLOW_VECTOR_STORE_PROVIDER=milvus` 并提供 `TRIFLOW_MILVUS_URI`，跑知识切片 upsert/search 集成测试后，才能写“已完成真实 Milvus 联调” |
| Qwen / Llama | 已有 Qwen/Llama 适配器和配置项 | 基本达标 | 论文写模型适配层，不写微调已完成 |
| LangChain 或同类记忆增强 | 未见 LangChain 依赖；已有自研 MemoryService 和 RetrievalService | 部分达标 | 可以写“同类记忆增强机制”，不要写“使用 LangChain” |
| Docker | Dockerfile、Docker Compose、AI service 编排已存在；compose config 曾通过 | 部分达标 | 需要实际 `docker compose up -d --build` 联调和健康检查，才能写容器部署已验证 |
| Kubernetes | 未见 k8s/helm/Deployment 清单 | 未达标 | 新增 `k8s/` 最小清单：server、web、ai-service、mysql、redis、milvus；至少 `kubectl apply --dry-run=client` 通过 |

## 5. 论文与实验硬要求对照

| 开题报告要求 | 当前状态 | 审计判断 | 怎么补 |
| --- | --- | --- | --- |
| UML 建模核心业务流 | 文档有流程、状态、契约，但未见标准 UML 图产物 | 部分达标 | 补用例图、活动图、时序图、状态图，可用 Mermaid/PlantUML 渲染 |
| 匹配算法数学模型 | 有匹配流程实现，无 Beta 分布数学模型 | 未达标 | 补 Beta 等待耐心公式、参数表、示例计算和测试 |
| A/B Testing 测试 Prompt 策略 | 有单测和烟测，无 A/B 对照实验 | 未达标 | 固定 10 条输入，对比“基础 Prompt / 角色约束 Prompt”，人工或规则评分并形成表格 |
| 测试不同量化等级对延迟和显存影响 | 无量化等级实验 | 未达标 | 如果无法做显存实验，至少用本地 Ollama 量化模型或配置说明做小规模响应时间对比；否则论文写为局限与展望 |
| 用户评估法，问卷和访谈 | 无真实用户评估材料 | 未达标 | 准备 5-10 人小样本问卷，指标包括沉浸感、互动自然度、易用性、等待体验；形成统计表 |
| 第六章性能测试 | 已补本机演示入口延迟采样，`8001/7100/7200` 三类入口共 `9/9` 请求成功；已补三人动作链路耗时采样，`3/3` 动作 accepted，动作 p50 `3138.29ms`、p95 `5789.39ms`；已补 AI Service 预算采样，`npc/respond` p50 `2811.13ms`、p95 `10200.14ms`；已补单次 4 人匹配耗时 `4605.64ms`；尚未覆盖并发压测 | 部分达标 | 论文可写“本地演示基础响应时间、AI 回复预算、三人同局动作链路采样和单次 4 人匹配样本”；不能写生产性能达标，若时间允许再补 3/6/9 用户并发 |
| 第六章算法评估 | 匹配算法和 NPC 选角可评估，但尚未形成评估表 | 未达标 | 补匹配等待时间/成功率、NPC 目标选择准确率、剧情推进成功率 |
| 第六章用户体验评估 | 目前没有问卷结果 | 未达标 | 做问卷或至少专家评审表；论文中不要伪造用户调研 |

## 6. 已经可以写入论文的事实

以下内容已有较强证据，可以作为论文主体：

- 系统采用 Web 前端、Spring Boot 业务服务、FastAPI AI 服务的分层架构。
- 创作者端覆盖剧本主档、角色、剧情节点、线索和发布评估流程。
- 玩家端覆盖大厅选本、匹配、开局、局内动作、时间线、TTS API 和结算。
- AI 服务覆盖创作辅助、NPC 响应、记忆写入、一致性校验、Qwen/Llama/OpenAI 兼容模型适配。
- AI 服务已补齐可配置向量检索适配层，默认内存模式支撑离线演示，`milvus` 模式通过 `pymilvus` 连接真实向量库。
- 本地 RAG 演示脚本已产出 `output/local-rag-demo-result.json`，可作为论文中“检索增强最小闭环”的证据材料。
- 本机延迟采样脚本已产出 `output/local-demo-latency-result.json`，可作为论文中“本地演示环境可访问性与基础响应时间”的证据材料。
- 终局 / 结算证据脚本已产出 `output/lamp-contract-ending-evidence-result.json`，可作为论文中“创作者终局节点 + 玩家结算终局”的证据材料。
- 三人动作链路耗时采样已产出 `output/lamp-contract-action-latency-result.json`，可作为论文第六章“本地三人同局动作链路采样”的证据材料。
- AI 回复预算采样已产出 `output/larp-ai-response-budget-result.json`，可作为论文第六章“AI Service 单接口响应预算”的证据材料；当前 p95 超过 2 秒，不能写延迟目标达成。
- 四人《夜巡血簿》匹配 smoke 已产出 `output/night-watch-four-player-smoke-result.json`，可作为论文第六章“单次 4 人样例局匹配”的证据材料；不能外推为完整 `4-8 人`区间稳定达标。
- Three.js 浏览器验证已产出 `output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json` 和截图，可作为论文中“基础虚拟场景承载”的证据材料。
- 《灯影旧契》样例已经形成三人可玩闭环，并有浏览器截图和 summary 证据。
- 现有自动化测试和浏览器验证可以支撑“系统具备 MVP 演示能力”。

## 7. 不能直接写入论文的表述

以下表述当前没有足够证据，不能写成已完成：

- 系统已完整实现高拟真 Three.js 沉浸式虚拟空间。
- 系统已接入生产级 Milvus 向量数据库并完成国风知识图谱 RAG。
- 系统已达到 `<= 2 秒` 端到端交互响应目标。
- 系统已完成模型量化和流式响应优化。
- 系统已完成 Kubernetes 部署。
- 系统已完成 Beta 分布智能匹配算法。
- 系统已完成多模态分镜、立绘、背景音效自动生成。
- 系统已接入图片生成模型并自动生成场景图或角色立绘。
- 系统已构建 NPC 社会关系网络并产生涌现式剧情。
- 系统已完成用户问卷、访谈、A/B 测试和性能压测。

## 8. 补齐路线

### 8.1 最低论文过关路线

如果目标是尽快进入论文阶段，建议至少补齐：

1. 性能测试报告：当前已有本机基础入口、三人动作链路 p50/p95 和单次 4 人匹配样本；若时间允许继续补并发样本。
2. 用户体验评估：小样本问卷和结果表。
3. UML 与状态图：用图表补论文第三、四章。
4. 终局状态验证：当前已补 `node-ending/ENDING` 创作者图证据和玩家结算证据；论文中保留 runtime 未跳到 `node-ending` 的边界。
5. Three.js 后续增强：当前已补基础轻场景，若时间允许再扩展场景资产配置、NPC 空间动线和更高拟真交互。

这样论文可以写成“主链路完整实现，RAG/Milvus/Kubernetes/高并发为扩展与局限”。

### 8.2 严格对齐开题报告路线

如果要求开题报告每项都必须完成，建议继续实现：

1. 接入真实 Milvus 和国风知识库检索。
2. 实现或验证 SSE/WebSocket 流式 AI 响应。
3. 增加 Beta 分布等待耐心匹配模型。
4. 增加 Kubernetes 最小部署清单。
5. 增加 A/B Prompt 对照实验、量化实验、算法评估和用户评估。
6. 增加多模态创作的最小原型：生成分镜文本、立绘提示词、背景音效提示词。
7. 增加 NPC 关系网络原型：角色关系图、关系影响回复或剧情推进。

这条路线工作量明显更大，但能最大程度避免论文与开题报告不一致。

## 9. 论文写作建议

论文应采用“实现事实 + 边界说明 + 后续展望”的写法：

- 对已经实现的主链路，要用截图、接口表、测试表、状态图支撑。
- 对只完成原型的能力，要写“设计并实现了基础原型”，不要写“生产级完成”。
- 对未完成的硬点，要么补实现，要么放入“局限性与未来展望”，不能在第五章实现部分冒充已完成。
- 第六章不能只写功能测试，至少要补性能、算法和体验三类结果表，否则不符合开题提纲。
