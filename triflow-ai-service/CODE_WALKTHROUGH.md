# Triflow AI Service 代码走读说明

本文档用于说明 `triflow-ai-service` 中每个包、每个主要代码文件的职责，以及一次请求从进入 FastAPI 路由到执行具体业务逻辑、调用模型适配器、写入记忆和返回结果的完整过程。

## 1. 服务定位

`triflow-ai-service` 是“沉浸式国风剧本杀平台”的 AI 编排服务。它不直接面对浏览器用户，而是被 Java 后端 `triflow-server` 通过内部接口调用。

核心能力分为四类：

1. 创作者 AI 辅助：为剧本主档、角色、剧情、线索、可玩性评估生成建议。
2. NPC 对话：根据玩家输入、当前对局硬状态、可见线索和记忆生成 NPC 回复。
3. 对局记忆：将 NPC 回复后的记忆候选写入热记忆和向量检索存储。
4. 一致性检查：在回复返回前检查是否泄露隐藏线索、是否在结束局继续推进等。

默认启动命令：

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

默认服务地址：

```text
http://127.0.0.1:8001
```

## 2. 请求进入后的总流程

一次 HTTP 请求进入 AI 服务后，大体会经过以下链路：

```text
uvicorn
  -> app/main.py 创建 FastAPI app
  -> app/api/router.py 汇总业务路由
  -> app/api/routes/*.py 命中具体接口
  -> app/api/deps.py 校验 X-Internal-Service-Token 并取得 ServiceContainer
  -> app/core/dependencies.py 懒加载并缓存服务对象
  -> app/services/*.py 执行业务流程
  -> app/retrieval/*.py 查询 RAG 证据或最近记忆
  -> app/tools/*.py 对请求做场景化编排、校验或回退
  -> app/adapters/*.py 选择模型适配器并生成内容
  -> app/schemas/*.py 校验请求/响应结构
  -> 返回 JSON 给 Java 后端
```

其中 `app/api/deps.py` 是请求级公共入口，所有业务路由都会先经过内部 token 校验。`app/core/dependencies.py` 负责组装服务对象，使用 `@lru_cache` 缓存，因此同一个 Python 进程内会复用同一组 service、memory store 和 vector store。

## 3. 四个接口的执行链路

### 3.1 创作者 AI 辅助 `/internal/ai/creator-assist`

入口文件：

```text
app/api/routes/creator_assist.py
```

请求流：

```text
POST /internal/ai/creator-assist
  -> creator_assist()
  -> require_internal_service_token()
  -> get_container()
  -> ServiceContainer.creator_assist_service.assist(request)
  -> RetrievalService.retrieve_for_creator(request)
  -> ModelAdapterRegistry.resolve()
  -> CreatorToolOrchestrator.assist(request, evidence, adapter)
  -> CreatorToolRegistry.resolve(request.scene)
  -> 具体 scene 的工具流水线
  -> OpenAICompatibleAdapter.generate_creator_assist()
  -> CreatorAssistResponse
```

具体逻辑：

1. `creator_assist.py` 接收 `CreatorAssistRequest`。
2. `deps.py` 校验请求头 `X-Internal-Service-Token`。
3. `creator_assist_service.py` 先调用 `RetrievalService.retrieve_for_creator()`，从 `guofeng_knowledge` 向量集合查国风知识证据。
4. 如果没有查到证据，`RetrievalService` 会返回一条默认证据：提示保持国风语义和角色身份一致。
5. `ModelAdapterRegistry.resolve()` 按默认配置选择模型适配器，默认是 `qwen`。
6. `CreatorToolOrchestrator` 根据 `request.scene` 判断是否有专门的工具流水线。
7. 如果 scene 是：
   - `SCRIPT_CREATE`：走剧本主档候选生成流水线。
   - `ROLE_EDITOR`：走角色候选生成流水线。
   - `CLUE_EDITOR`：走线索候选生成流水线。
   - `PLOT_EDITOR`：走剧情节点候选生成流水线。
   - `PLAYABILITY_EVALUATION`：走本地可玩性评估工具，不调用模型。
8. 如果 scene 没有匹配工具流水线，则直接调用 `adapter.generate_creator_assist()` 做通用建议生成。
9. 最终封装为 `CreatorAssistResponse`，包含 `requestId`、`suggestions`、`riskNotes`、`operationMode`、`structuredPayload`、`riskFlag`、`confidenceLevel`。

### 3.2 NPC 回复 `/internal/ai/npc/respond`

入口文件：

```text
app/api/routes/npc.py
```

请求流：

```text
POST /internal/ai/npc/respond
  -> npc_respond()
  -> require_internal_service_token()
  -> get_container()
  -> ServiceContainer.npc_interaction_service.respond(request)
  -> RetrievalService.retrieve_for_npc(request)
  -> NpcToolOrchestrator.prepare(request, evidence)
  -> NpcActionNormalizerTool
  -> NpcReplyPolicyTool
  -> NpcRequestEnricherTool
  -> ModelAdapterRegistry.resolve(provider)
  -> adapter.generate_npc_reply(prepared_request, evidence)
  -> ConsistencyService.check()
  -> MemoryService.upsert()，仅在一致性通过时写入
  -> NpcRespondResponse
```

具体逻辑：

1. `npc.py` 接收 `NpcRespondRequest`。
2. `NpcInteractionService.respond()` 先调用 `RetrievalService.retrieve_for_npc()`。
3. `retrieve_for_npc()` 会从三类来源取证据：
   - `script_memory`：按 `scriptId` 查剧本级记忆。
   - `plot_memory`：按 `sessionId` 查对局级记忆。
   - `RedisMemoryStore.list_recent()`：取最近几条热记忆。
4. 如果没有任何证据，系统会返回一条默认角色卡证据，要求依据角色卡和公开线索保守回答。
5. `NpcToolOrchestrator.prepare()` 执行三段工具：
   - `NpcActionNormalizerTool`：识别玩家动作类型、文本、意图和命中的可见线索。
   - `NpcReplyPolicyTool`：根据意图生成回复目标、聚焦线索、fallback 回复和场景动作。
   - `NpcRequestEnricherTool`：把工具分析结果写入 `outputConstraint.toolkit`，供模型提示词使用。
6. `ModelAdapterRegistry.resolve(provider)` 选择模型适配器。`provider` 可从 `request.outputConstraint.provider` 指定；未指定时使用默认 provider。
7. `OpenAICompatibleAdapter.generate_npc_reply()` 构造 NPC 提示词，要求模型返回 JSON。
8. 如果没有配置真实模型接口，或模型调用失败、返回不合格，本地 fallback 会根据 `replyPolicy` 生成保守回复。
9. 生成内容后，`ConsistencyService.check()` 执行返回前一致性检查。
10. 如果一致性不通过，系统返回 `suggestedFallbackReply`，不写入记忆。
11. 如果一致性通过，`_persist_memory_candidates()` 将模型或 fallback 生成的记忆候选写入 `MemoryService`。
12. 最终返回 `NpcRespondResponse`，包含回复文本、场景动作、记忆候选、风险标记、置信度和证据引用。

### 3.3 记忆写入 `/internal/ai/memory/upsert`

入口文件：

```text
app/api/routes/memory.py
```

请求流：

```text
POST /internal/ai/memory/upsert
  -> upsert_memory()
  -> require_internal_service_token()
  -> get_container()
  -> ServiceContainer.memory_service.upsert(request)
  -> MemoryStore.append()
  -> VectorStore.upsert(collection_name="plot_memory")
  -> MemoryUpsertResponse
```

具体逻辑：

1. `memory.py` 接收 `MemoryUpsertRequest`。
2. `MemoryService.upsert()` 先调用 `memory_store.append()` 写入热记忆。
3. 当前实现 `RedisMemoryStore` 不是外部 Redis，而是进程内 `defaultdict(list)` 占位实现。
4. 然后调用 `vector_store.upsert()` 写入 `plot_memory` 集合，用于后续 NPC 检索。
5. 返回 `MemoryUpsertResponse`，包含 `memoryId`、`memoryType` 和 `stored`。

### 3.4 一致性检查 `/internal/ai/consistency/check`

入口文件：

```text
app/api/routes/consistency.py
```

请求流：

```text
POST /internal/ai/consistency/check
  -> check_consistency()
  -> require_internal_service_token()
  -> get_container()
  -> ServiceContainer.consistency_service.check(request)
  -> ConsistencyCheckResponse
```

具体逻辑：

1. `consistency.py` 接收 `ConsistencyCheckRequest`。
2. `ConsistencyService.check()` 检查以下条件：
   - `candidateReply` 是否为空。
   - `sessionStatus` 是否已经结束。
   - 回复是否包含 `hardState.hiddenClueNames` 中的隐藏线索名。
   - 开场阶段是否直接出现“结局”等终局信息。
3. 如果无问题，返回 `passed=true`、`riskFlag=NONE`。
4. 如果有问题，返回 `passed=false`、`riskFlag=STATE_CONFLICT`，并给出 `suggestedFallbackReply`。

## 4. 启动与依赖注入文件

### `app/main.py`

FastAPI 应用入口。

- `create_app()` 读取 `get_settings()`。
- 创建 `FastAPI` 实例，设置标题、版本和描述。
- 调用 `app.include_router(api_router)` 注册所有业务路由。
- 文件底部 `app = create_app()` 是 uvicorn 启动时加载的对象。

### `app/api/router.py`

路由汇总文件。

- 创建 `api_router = APIRouter()`。
- 依次引入并注册：
  - `creator_assist_router`
  - `npc_router`
  - `memory_router`
  - `consistency_router`

这个文件负责把分散在 `app/api/routes/` 下的业务路由合并到 FastAPI 应用。

### `app/api/deps.py`

请求级公共依赖。

- `require_internal_service_token()` 从请求头读取 `X-Internal-Service-Token`，与 `settings.internal_service_token` 比较，不一致时抛出 401。
- `get_container()` 返回全局服务容器 `ServiceContainer`。

所有业务路由都通过 `dependencies=[Depends(require_internal_service_token)]` 使用这个鉴权。

### `app/core/config.py`

环境变量配置中心。

- `Settings` 是不可变 dataclass，保存服务名、API 前缀、内部 token、模型 provider、OpenAI 兼容接口、Milvus 配置等。
- `Settings.from_env()` 从 `.env` 和系统环境变量读取配置。
- `get_settings()` 使用 `@lru_cache` 缓存配置，避免每次请求重复读取。

注意：当前各路由文件的 prefix 是硬编码 `/internal/ai`，`TRIFLOW_AI_API_PREFIX` 目前属于预留配置。

### `app/core/dependencies.py`

服务对象装配中心。

- 创建向量存储：`create_vector_store(settings)`。
- 创建热记忆存储：`RedisMemoryStore()`。
- 创建检索服务：`RetrievalService`。
- 创建一致性服务：`ConsistencyService`。
- 创建模型适配器注册表：`ModelAdapterRegistry`。
- 创建创作者服务：`CreatorAssistService`。
- 创建记忆服务：`MemoryService`。
- 创建 NPC 交互服务：`NpcInteractionService`。
- 返回 `ServiceContainer`。

这个函数同样用 `@lru_cache` 缓存，因此同一进程内的内存记忆和向量存储会持续存在，直到服务重启。

## 5. API 路由文件

### `app/api/routes/creator_assist.py`

创作者辅助接口。

- 路由前缀：`/internal/ai`
- 接口：`POST /creator-assist`
- 请求模型：`CreatorAssistRequest`
- 响应模型：`CreatorAssistResponse`
- 调用：`container.creator_assist_service.assist(request)`

它本身不写业务逻辑，只负责 HTTP 到 service 的转发。

### `app/api/routes/npc.py`

NPC 回复接口。

- 路由前缀：`/internal/ai`
- 接口：`POST /npc/respond`
- 请求模型：`NpcRespondRequest`
- 响应模型：`NpcRespondResponse`
- 调用：`container.npc_interaction_service.respond(request)`

### `app/api/routes/memory.py`

记忆写入接口。

- 路由前缀：`/internal/ai`
- 接口：`POST /memory/upsert`
- 请求模型：`MemoryUpsertRequest`
- 响应模型：`MemoryUpsertResponse`
- 调用：`container.memory_service.upsert(request)`

### `app/api/routes/consistency.py`

一致性检查接口。

- 路由前缀：`/internal/ai`
- 接口：`POST /consistency/check`
- 请求模型：`ConsistencyCheckRequest`
- 响应模型：`ConsistencyCheckResponse`
- 调用：`container.consistency_service.check(request)`

### `app/api/__init__.py`、`app/api/routes/__init__.py`

包标记文件，无业务逻辑。作用是让 Python 将目录识别为可导入包。

## 6. Schema 数据模型文件

### `app/schemas/common.py`

公共响应结构。

- `MemoryCandidate`：模型返回的记忆候选，包含摘要、类型、重要性、标签。
- `EvidenceRef`：检索证据引用，包含引用 ID、来源、片段、分数和元数据。

### `app/schemas/creator_assist.py`

创作者辅助请求和响应模型。

- `CreatorAssistRequest`：包含 `scriptId`、`scriptVersionId`、`assistType`、`scene`、`contextPayload`、`worldType`、`sourceText`、`instruction`、`constraints`。
- `CreatorAssistResponse`：包含请求 ID、建议、风险提示、操作模式、结构化载荷、风险标记和置信度。

`scene` 是决定工具流水线的关键字段。

### `app/schemas/npc.py`

NPC 回复请求和响应模型。

- `NpcRespondRequest`：包含会话、房间、剧本、NPC、玩家动作、硬状态、最近上下文、检索策略和输出约束。
- `NpcRespondResponse`：包含回复文本、场景动作、记忆候选、风险标记、置信度和证据引用。

`hardState` 是防剧透和状态一致性检查的重要输入。

### `app/schemas/memory.py`

记忆写入请求和响应模型。

- `MemoryUpsertRequest`：包含会话 ID、记忆类型、来源事件、摘要、标签和重要性。
- `MemoryUpsertResponse`：返回记忆 ID、记忆类型和是否写入成功。

### `app/schemas/consistency.py`

一致性检查请求和响应模型。

- `ConsistencyCheckRequest`：包含会话 ID、候选回复、硬状态、可见线索、分支状态和检查模式。
- `ConsistencyCheckResponse`：包含是否通过、风险标记、问题列表和建议 fallback 回复。

### `app/schemas/__init__.py`

包标记文件，无业务逻辑。

## 7. Service 业务服务文件

### `app/services/creator_assist_service.py`

创作者辅助的应用服务。

核心方法：`assist()`

执行步骤：

1. 调用 `retrieval_service.retrieve_for_creator()` 查找国风知识证据。
2. 将 `RetrievedEvidence` 转换为 API 层使用的 `EvidenceRef`。
3. 调用 `model_registry.resolve()` 取得默认模型适配器。
4. 调用 `tool_orchestrator.assist()` 按 scene 执行工具流水线或直接生成。
5. 把工具执行结果组装为 `CreatorAssistResponse`。

### `app/services/npc_service.py`

NPC 对话主服务。

核心方法：`respond()`

执行步骤：

1. 调用 `retrieve_for_npc()` 查询剧本记忆、对局记忆和热记忆。
2. 调用 `NpcToolOrchestrator.prepare()` 规范化玩家动作并生成回复策略。
3. 从 `outputConstraint.provider` 或默认配置选择模型适配器。
4. 调用模型适配器 `generate_npc_reply()` 生成回复。
5. 调用 `ConsistencyService.check()` 做返回前防剧透检查。
6. 一致性失败时，使用 fallback 回复并跳过记忆写入。
7. 一致性成功时，将 `memory_candidates` 写入 `MemoryService`。
8. 返回结构化 NPC 回复。

辅助方法：

- `_normalize_visible_clues()`：兼容字符串形式和字典形式的可见线索。
- `_persist_memory_candidates()`：为记忆补充 `script:`、`room:`、`stage:` 标签后写入。

### `app/services/memory_service.py`

记忆写入服务。

核心方法：`upsert()`

执行步骤：

1. 写入热记忆：`memory_store.append()`。
2. 写入向量检索集合：`vector_store.upsert(collection_name="plot_memory")`。
3. 返回 `MemoryUpsertResponse`。

### `app/services/consistency_service.py`

状态一致性和防剧透检查服务。

核心方法：`check()`

检查规则：

- 回复不能为空。
- 已结束会话不能继续推进剧情。
- 不能泄露 `hiddenClueNames` 中的隐藏线索。
- 开场阶段不能直接给出终局信息。

如果失败，会返回保守 fallback 回复。

### `app/services/creator_tool_orchestrator.py`

创作者工具编排器。

核心方法：`assist()`

执行步骤：

1. 调用 `CreatorToolRegistry.resolve(request.scene)` 查找工具流水线。
2. 如果没有工具流水线，直接调用模型适配器生成通用建议。
3. 如果有工具流水线，创建 `CreatorToolContext`。
4. 按顺序执行工具的 `run(context)`。
5. 从 context 中提取建议、风险提示、结构化载荷和操作模式。

### `app/services/npc_tool_orchestrator.py`

NPC 工具编排器。

核心方法：`prepare()`

执行步骤：

1. 创建 `NpcToolContext`。
2. 调用 `NpcToolRegistry.resolve()` 获取固定 NPC 工具流水线。
3. 依次执行动作规范化、回复策略、请求增强。
4. 返回 `NpcToolExecutionResult`。

### `app/services/__init__.py`

包标记文件，无业务逻辑。

## 8. 模型适配器文件

### `app/adapters/model_adapter.py`

模型适配器抽象层。

- `GeneratedNpcReply`：模型或 fallback 生成的 NPC 回复内部结果。
- `GeneratedCreatorAssist`：模型或 fallback 生成的创作者建议内部结果。
- `ModelAdapter`：抽象基类，定义两个必须实现的方法：
  - `generate_creator_assist()`
  - `generate_npc_reply()`

业务服务依赖这个抽象，而不是直接依赖具体模型。

### `app/adapters/openai_compatible_adapter.py`

OpenAI 兼容模型的主要实现文件，也是 AI 生成逻辑最集中的文件。

核心公开方法：

- `generate_creator_assist()`：创作者辅助入口。
- `generate_npc_reply()`：NPC 回复入口。

创作者辅助处理：

1. 根据 `request.scene` 判断是否是 `PLOT_EDITOR`、`SCRIPT_CREATE`、`ROLE_EDITOR`、`CLUE_EDITOR`。
2. 场景明确时进入专门的 `_generate_*_assist()` 方法。
3. 专门方法会构造场景提示词，并要求模型按 JSON schema 返回。
4. 如果 provider 不支持 `response_format`，`_chat_with_response_format_fallback()` 会在非网络/超时错误时退回普通请求。
5. 返回内容经过 `_normalize_model_output()` 清理 `<think>`、Markdown JSON 代码块和多余逗号。
6. JSON 解析成功后，提取结构化字段和建议。
7. 如果没有配置模型或解析失败，进入对应 `_fallback_*_assist()` 本地回退。

NPC 回复处理：

1. 检查模型配置是否完整。
2. 构造 NPC 提示词，要求返回 `reply_text`、`scene_action`、`memory_candidates`、`risk_flag`、`confidence_level`。
3. 解析模型 JSON。
4. 对 `memory_candidates` 做标准化。
5. 如果 `includeNextStepInReply` 为真，会通过 `_ensure_npc_next_step_cue()` 补一句“下一步”提示。
6. 如果模型不可用或输出不合格，使用 `_fallback_npc_reply()`。

重要辅助逻辑：

- `_is_configured()`：只有 base URL、API key 和模型名都有值时才调用真实模型。
- `_get_client()`：懒加载 OpenAI client。
- `_chat()`：统一调用 OpenAI-compatible Chat Completions。
- `_extract_*_assist()`：把模型 JSON 转成内部结构。
- `_fallback_*()`：离线演示和异常兜底。
- `_normalize_npc_memory_candidates()`：保证 NPC 回复后总能产生可写入的记忆候选。

### `app/adapters/qwen_adapter.py`

通义千问适配器。

- 继承 `OpenAICompatibleAdapter`。
- `provider_name = "qwen"`。
- `model_name` 返回 `settings.qwen_model`。

### `app/adapters/llama_adapter.py`

Llama 适配器。

- 继承 `OpenAICompatibleAdapter`。
- `provider_name = "llama"`。
- `model_name` 返回 `settings.llama_model`。

### `app/adapters/registry.py`

模型适配器注册表。

- 初始化时注册 `qwen` 和 `llama` 两个 provider。
- `resolve(provider)` 根据传入 provider 或默认 provider 返回适配器。
- 如果传入未知 provider，会回退到默认 provider。

### `app/adapters/__init__.py`

包标记文件，无业务逻辑。

## 9. RAG 与向量检索文件

### `app/retrieval/vector_store.py`

向量存储抽象接口。

- `upsert(collection_name, text, metadata)`：写入文本和元数据。
- `search(collection_name, query, limit, filters)`：按查询文本和过滤条件检索证据。

### `app/retrieval/models.py`

检索结果模型。

- `RetrievedEvidence`：包含引用 ID、来源集合、证据片段、分数、元数据。

### `app/retrieval/in_memory_vector_store.py`

本地内存向量存储替代实现。

- 使用 `defaultdict(list)` 保存集合。
- `upsert()` 生成 `vec_` 开头 ID 并保存文本。
- `search()` 按 metadata filters 过滤，再用简单文本相似度打分。
- `_score()` 支持包含匹配、token 重叠和中文字符重叠。

这是默认实现，适合本地演示和单元测试。

### `app/retrieval/milvus_vector_store.py`

Milvus 向量存储实现。

- 使用 `pymilvus.MilvusClient`。
- 首次写入集合时自动创建 schema 和索引。
- 写入字段包括：
  - `id`
  - `text`
  - `embedding`
  - `metadata_json`
  - 动态 metadata 字段
- `search()` 会先加载集合，再用 COSINE 检索。
- `_build_filter()` 把 filters 转成 Milvus 表达式。
- `_to_evidence()` 把 Milvus 搜索结果转换为 `RetrievedEvidence`。
- 保护 `id`、`text`、`embedding`、`metadata_json` 等保留字段不被 metadata 覆盖。

### `app/retrieval/vector_store_factory.py`

向量存储工厂。

- `TRIFLOW_VECTOR_STORE_PROVIDER=memory` 时返回 `InMemoryVectorStore`。
- `TRIFLOW_VECTOR_STORE_PROVIDER=milvus` 时返回 `MilvusVectorStore`。
- 其他值会抛出 `ValueError`。

### `app/retrieval/retrieval_service.py`

业务检索服务。

创作者检索：

- `retrieve_for_creator()` 查询 `guofeng_knowledge`。
- 查询条件由 `worldType + instruction` 组成。
- 如果没有结果，返回一条默认国风知识证据。

NPC 检索：

- `retrieve_for_npc()` 从三处拿证据：
  - `script_memory`：剧本级记忆，按 `scriptId` 过滤。
  - `plot_memory`：对局级记忆，按 `sessionId` 过滤。
  - `memory_store.list_recent()`：最近热记忆。
- 如果没有结果，返回角色卡默认证据。

### `app/retrieval/__init__.py`

包标记文件，无业务逻辑。

## 10. 记忆存储文件

### `app/memory/models.py`

热记忆内部数据结构。

- `MemoryRecord`：包含记忆 ID、会话 ID、类型、摘要、标签、重要性和元数据。

### `app/memory/store.py`

热记忆抽象接口。

- `append()`：追加记忆。
- `list_recent()`：读取某个会话最近的记忆。

### `app/memory/redis_memory_store.py`

热记忆实现。

虽然文件名叫 `redis_memory_store.py`，当前代码实际是本地内存占位实现。

- `self._records` 是按 `session_id` 分组的内存列表。
- `append()` 创建 `mem_` 开头 ID 并追加。
- `list_recent()` 倒序返回最近 N 条记忆。

这意味着服务重启后热记忆会丢失；但 `MemoryService` 同时会把摘要写入 vector store。

### `app/memory/__init__.py`

包标记文件，无业务逻辑。

## 11. 创作者工具文件

### `app/tools/creator_tool_types.py`

创作者工具上下文和协议定义。

- `CreatorToolContext`：工具流水线共享上下文，保存 request、evidence、adapter、准备后的请求、原始模型结果、建议、风险提示、结构化载荷等。
- `CreatorAssistExecutionResult`：工具流水线最终输出。
- `CreatorAssistTool`：工具协议，约定工具必须实现 `run(context)`。

### `app/tools/creator_tool_registry.py`

创作者工具注册表。

根据 `scene` 返回对应工具流水线：

- `CLUE_EDITOR`：
  - `ClueContextFormatterTool`
  - `ClueJsonGeneratorTool`
  - `ClueSchemaValidatorTool`
  - `ClueRiskNotifierTool`
- `ROLE_EDITOR`：
  - `RoleContextFormatterTool`
  - `RoleJsonGeneratorTool`
  - `RoleSchemaValidatorTool`
  - `RoleRiskNotifierTool`
- `SCRIPT_CREATE`：
  - `ScriptCreateContextFormatterTool`
  - `ScriptCreateJsonGeneratorTool`
  - `ScriptCreateSchemaValidatorTool`
  - `ScriptCreateRiskNotifierTool`
- `PLOT_EDITOR`：
  - `PlotContextFormatterTool`
  - `PlotJsonGeneratorTool`
  - `PlotSchemaValidatorTool`
  - `PlotMergeGuardTool`
  - `PlotRiskNotifierTool`
- `PLAYABILITY_EVALUATION`：
  - `PlayabilityEvaluatorTool`

### `app/tools/script_create_tools.py`

剧本主档生成工具。

- `ScriptCreateContextFormatterTool`：把当前草稿字段整理进 `sourceText`，并在 instruction 中限制模型只返回主档字段。
- `ScriptCreateJsonGeneratorTool`：调用 adapter 生成候选，把模型结果写入 context。
- `ScriptCreateSchemaValidatorTool`：规范化 title、theme、worldType、summary、人数和时长；如果模型结果无效，生成最小 fallback 主档候选。
- `ScriptCreateRiskNotifierTool`：提示缺少摘要、人数范围或时长等风险。

辅助函数负责复制 Pydantic 请求、字符串清理、正整数解析、提取用户真实意图和构造建议文案。

### `app/tools/role_tools.py`

角色设定生成工具。

- `RoleContextFormatterTool`：整理当前角色类型、公开设定、私有设定、说话风格到 prompt 上下文。
- `RoleJsonGeneratorTool`：调用 adapter 生成角色候选。
- `RoleSchemaValidatorTool`：规范化角色名、角色类型、公开设定、私有设定、说话风格、目标和禁忌；无效时生成最小角色候选。
- `RoleRiskNotifierTool`：提示补充角色目标和禁忌边界。

### `app/tools/clue_tools.py`

线索定义生成工具。

- `ClueContextFormatterTool`：整理当前线索标题、揭示阶段、可见性规则和验证规则。
- `ClueJsonGeneratorTool`：调用 adapter 生成线索候选。
- `ClueSchemaValidatorTool`：规范化 title、revealStageId、visibilityRule、verifyRule；无效时生成最小线索候选。
- `ClueRiskNotifierTool`：提示补充揭示阶段和验证规则。

### `app/tools/plot_tools.py`

剧情节点生成工具。

- `PlotContextFormatterTool`：读取当前剧情节点和分支，整理成 prompt 上下文，并注入操作模式。
- `PlotJsonGeneratorTool`：调用 adapter 生成剧情候选。
- `PlotSchemaValidatorTool`：把模型输出标准化为 `节点建议`、`节点类型`、`分支建议`；过滤占位文本、重复节点和未结构化说明。
- `PlotMergeGuardTool`：根据 `append`、`insert_after`、`rewrite_selected` 给出合并风险提示，避免模型建议直接覆盖既有剧情。
- `PlotRiskNotifierTool`：去重风险提示，必要时降低置信度。

这个文件是创作者剧情编排链路的关键保护层。

### `app/tools/playability_tools.py`

发布前可玩性评估工具。

这个工具不调用外部模型，而是本地规则评估。

检查维度：

- 主档边界：标题、摘要、人数、时长是否完整。
- 玩家角色：玩家角色数量是否满足目标人数，角色是否有驱动力。
- AI NPC 职责：是否有可承接口供、验证或推进的 NPC。
- 剧情阶段：是否覆盖开场、调查、对质/收束。
- 分支与结束条件：是否存在导向终局的分支。
- 线索链：是否有具备揭示和验证规则的关键线索。

输出内容：

- `score`
- `grade`
- `checks`
- `missingSections`
- `recommendedNextActions`
- `demoPath`

### `app/tools/__init__.py`

包标记文件，无业务逻辑。

## 12. NPC 工具文件

### `app/tools/npc_tool_types.py`

NPC 工具上下文和协议定义。

- `NpcToolContext`：保存原始请求、证据、规范化动作、回复策略和增强后的请求。
- `NpcToolExecutionResult`：工具流水线最终输出。
- `NpcAssistTool`：工具协议，约定实现 `run(context)`。

### `app/tools/npc_tool_registry.py`

NPC 工具注册表。

当前固定返回三段工具：

1. `NpcActionNormalizerTool`
2. `NpcReplyPolicyTool`
3. `NpcRequestEnricherTool`

NPC 链路不按 scene 分流，而是所有 NPC 回复都走这三段预处理。

### `app/tools/npc_tools.py`

NPC 回复预处理和 fallback 策略核心文件。

关键词常量：

- `PROGRESS_HINT_KEYWORDS`：识别“下一步、怎么办、无从下手”等推进请求。
- `QUESTION_KEYWORDS`：识别普通问题。
- `NPC_SCOPE_KEYWORDS`：识别“为什么其他 NPC 不回复”等范围问题。
- `VOICE_CHECK_KEYWORDS`：识别“听得见吗”等语音/回应检查。
- `PUSHBACK_KEYWORDS`：识别玩家反向质疑。
- `ROLE_PROMPT_KEYWORDS`：识别点名 NPC 说话。

主要工具：

- `NpcActionNormalizerTool`：
  - 从 `playerAction.content/text` 读取玩家文本。
  - 推断动作类型：`SPEAK`、`INSPECT`、`USE_CLUE`。
  - 识别玩家意图：推进请求、调查、出示线索、普通提问等。
  - 匹配玩家文本中提到的可见线索。
- `NpcReplyPolicyTool`：
  - 根据动作类型、意图、当前阶段、可见线索和 NPC 角色名生成回复策略。
  - 策略中包含 fallback 回复、场景动作、聚焦线索、允许引用的线索标题。
  - 对部分 NPC，如账房老仆、掌灯侍女、更夫，提供更贴合角色口供的本地回复。
- `NpcRequestEnricherTool`：
  - 把 `normalizedAction` 和 `replyPolicy` 写入 `outputConstraint.toolkit`。
  - 后续模型 prompt 会优先使用 toolkit，降低跑偏和剧透概率。

## 13. 根目录配置文件

### `requirements.txt`

Python 依赖列表。

- `fastapi`：HTTP 服务框架。
- `pydantic`：请求/响应模型。
- `openai`：OpenAI-compatible 模型调用。
- `python-dotenv`：读取 `.env`。
- `pymilvus[model]`：Milvus 向量存储和 embedding。
- `Pillow`：生成分镜 PNG/PDF 素材。
- `uvicorn`：ASGI 服务启动器。

### `.env.example`

环境变量模板。

关键项：

- `TRIFLOW_INTERNAL_SERVICE_TOKEN`：内部服务鉴权 token。
- `TRIFLOW_DEFAULT_MODEL_PROVIDER`：默认模型 provider。
- `TRIFLOW_OPENAI_BASE_URL`、`TRIFLOW_OPENAI_API_KEY`：真实模型调用配置。
- `TRIFLOW_VECTOR_STORE_PROVIDER`：选择 `memory` 或 `milvus`。

### `Dockerfile`

容器启动配置。

- 基础镜像：`python:3.11-slim`。
- 工作目录：`/app`。
- 安装 `requirements.txt`。
- 拷贝 `app` 目录。
- 暴露端口：`8001`。
- 默认命令：`uvicorn app.main:app --host 0.0.0.0 --port 8001`。

### `.gitignore`

忽略本服务运行时或本地环境产生的文件。

## 14. 脚本文件

### `scripts/run_local_rag_demo.py`

本地 RAG 演示脚本。

执行逻辑：

1. 从环境变量构造 `Settings`。
2. 创建 vector store、memory store、retrieval service 和 memory service。
3. 写入一条 `guofeng_knowledge` 国风知识。
4. 调用 `retrieve_for_creator()` 验证创作者证据检索。
5. 写入一条对局记忆。
6. 调用 `retrieve_for_npc()` 验证 NPC 能检索 `plot_memory` 和热记忆。
7. 输出 JSON 到 `output/local-rag-demo-result.json`。

### `scripts/measure_local_demo_latency.py`

本地演示端点延迟采样脚本。

默认采样：

- AI 服务：`http://127.0.0.1:8001/internal/ai/consistency/check`
- Java 后端文档：`http://127.0.0.1:7100/doc.html`
- Web 前端：首页 `http://127.0.0.1:7200`

输出内容包括成功率、p50、p95、平均值、最小值、最大值和状态码列表。

### `scripts/measure_local_quantized_model.py`

本地量化模型实验脚本。

用途：

- 直接探测本地 OpenAI-compatible 模型接口。
- 验证模型能否输出合法 JSON。
- 采样创作者剧情节点生成和 NPC 回复生成两个任务。

如果本地模型服务不可达，结果为 `SKIPPED`，不代表主 AI 服务失败。

### `scripts/generate_storyboard_assets.py`

分镜素材生成脚本。

执行逻辑：

1. `build_storyboard()` 根据标题和剧情文本生成固定结构的四镜头分镜。
2. `export_storyboard_assets()` 导出 JSON、PNG、PDF。
3. `render_storyboard_image()` 使用 Pillow 绘制分镜图片。
4. `load_font()` 优先使用 Windows 中文字体，避免中文乱码。

这个脚本主要服务于论文和答辩素材。

### `scripts/__init__.py`

脚本包标记文件，无业务逻辑。

## 15. 测试文件

### `tests/test_ai_service_api.py`

API 契约测试。

覆盖点：

- 内部 token 鉴权。
- 创作者辅助响应结构。
- 未落库草稿的剧本主档辅助。
- 剧情辅助返回操作模式和风险提示。
- 发布页可玩性评估 payload。
- NPC 回复结构。
- 推进请求的无剧透提示。
- 出示线索时的场景动作。
- 记忆写入接口。
- 结束局回复的一致性拦截。

### `tests/test_creator_tool_orchestrator.py`

创作者工具流水线测试。

覆盖点：

- 剧情场景是否走内部工具链。
- 未标注三幕候选是否保留为节点。
- 有效剧情候选不被截断。
- 未结构化说明是否被忽略。
- `insert_after` 是否携带后继分支并给出风险提示。
- 占位文本和分支回声是否被替换为最小候选。
- 非剧情 scene 是否回退为直接模型生成。
- 角色、线索、可玩性评估是否走各自工具链。
- 不完整剧本是否被评估为阻塞。

### `tests/test_model_config_and_adapter.py`

模型配置与适配器测试。

覆盖点：

- 环境变量读取。
- 未配置 OpenAI-compatible 接口时走 fallback。
- 模型异常时 fallback。
- 超时错误不盲目 retry schema 请求。
- NPC 模型返回纯文本时走工具 fallback。
- 剧情、主档、角色、线索 JSON schema 解析。
- provider 拒绝 response_format 时退回普通请求。
- `insert_after` 目标节点是否进入 prompt。
- fallback 是否过滤前端控制行并优先提取用户真实意图。

### `tests/test_npc_memory_main_flow.py`

NPC 记忆主流程测试。

覆盖点：

- 中文查询能检索剧情记忆。
- NPC 回复后的记忆候选能用于后续轮次。
- `hardState.visibleClues` 支持字符串线索。
- 调查动作对应记忆类型。
- 询问其他 NPC 范围时不模板化复读。
- 普通对话 fallback 会随玩家文本变化。
- 字符串 `"false"` 不触发内联下一步。
- 点名账房老仆、掌灯侍女、画像 NPC 时有角色化回应。
- 不复读玩家原话。
- 声音检查、反向质疑不会被点名逻辑误判。
- 泄露隐藏线索时会被一致性检查拦截。

### `tests/test_milvus_vector_store.py`

向量存储测试。

覆盖点：

- 默认 provider 创建内存向量存储。
- provider 为 `milvus` 时必须提供 URI。
- Milvus upsert 和 search 的 metadata filter。
- metadata 不能覆盖保留字段。

### `tests/test_local_rag_demo.py`

本地 RAG 演示脚本测试。

- 验证 `run_local_rag_demo.py` 能写出结果 JSON。
- 验证创作者知识、plot memory、hot memory 三类证据链路。

### `tests/test_local_latency_report.py`

本地演示延迟报告测试。

- 验证采样函数能生成成功率和延迟统计。
- 验证输出 JSON 文件。

### `tests/test_local_quantized_model_report.py`

本地量化模型实验测试。

覆盖点：

- 本地模型不可达时返回 `SKIPPED`。
- 成功时统计 JSON 成功率和延迟。
- 必填字段类型错误时失败。
- 模型回复不是合法 JSON 时失败。

### `tests/test_storyboard_asset_generator.py`

分镜素材生成测试。

- 验证分镜包含场景描述、角色动作、镜头角度和文化元素。
- 验证 JSON、PNG、PDF 能正常导出。

## 16. 关键业务设计点

### 16.1 为什么需要工具流水线

直接让模型生成完整结果容易出现三个问题：

1. 输出内容跑到别的业务域，例如剧情页生成角色卡。
2. 输出字段不稳定，前端难以自动采纳。
3. 模型可能复读占位文本或覆盖已有剧情。

因此项目在 `app/tools/` 中加入工具流水线，先整理上下文，再调用模型，再做字段校验和风险提示。

### 16.2 为什么 NPC 回复要先经过工具编排

NPC 回复不是简单聊天。它必须考虑：

- 玩家当前是说话、调查还是出示线索。
- 玩家是否在请求推进提示。
- 玩家是否点名某个 NPC。
- 当前阶段和可见线索是什么。
- 是否允许给出下一步提示。
- 是否会泄露隐藏线索。

`npc_tools.py` 先把这些信息结构化，模型只需要在安全边界内生成文本。

### 16.3 为什么有本地 fallback

答辩、本地演示或离线环境下，真实大模型接口可能不可用。服务仍需稳定返回结构化 JSON，因此 `OpenAICompatibleAdapter` 提供 fallback：

- 创作者辅助会返回最小可用候选。
- NPC 回复会根据工具生成的 reply policy 返回保守答复。
- 可玩性评估完全使用本地规则，不依赖模型。

### 16.4 记忆如何进入下一轮对话

NPC 回复生成 `memory_candidates` 后：

1. `NpcInteractionService` 调用 `MemoryService.upsert()`。
2. `MemoryService` 写入热记忆。
3. 同时写入 `plot_memory` 向量集合。
4. 下一轮 `retrieve_for_npc()` 会检索 `plot_memory`，并读取最近热记忆。
5. 检索到的内容以 `EvidenceRef` 形式进入下一轮 prompt。

这形成了“玩家行动 -> NPC 回复 -> 记忆写入 -> 下轮检索 -> 更连贯回复”的闭环。

## 17. 维护时优先看哪些文件

如果修改接口鉴权或路由：

```text
app/api/deps.py
app/api/router.py
app/api/routes/*.py
```

如果修改启动配置或依赖注入：

```text
app/core/config.py
app/core/dependencies.py
```

如果修改创作者 AI 辅助：

```text
app/services/creator_assist_service.py
app/services/creator_tool_orchestrator.py
app/tools/creator_tool_registry.py
app/tools/script_create_tools.py
app/tools/role_tools.py
app/tools/clue_tools.py
app/tools/plot_tools.py
app/tools/playability_tools.py
app/adapters/openai_compatible_adapter.py
```

如果修改 NPC 回复：

```text
app/services/npc_service.py
app/services/npc_tool_orchestrator.py
app/tools/npc_tools.py
app/adapters/openai_compatible_adapter.py
app/services/consistency_service.py
```

如果修改记忆和检索：

```text
app/services/memory_service.py
app/memory/*
app/retrieval/*
```

如果新增模型 provider：

```text
app/adapters/model_adapter.py
app/adapters/openai_compatible_adapter.py
app/adapters/registry.py
app/core/config.py
.env.example
```

如果补论文或答辩证据：

```text
scripts/run_local_rag_demo.py
scripts/measure_local_demo_latency.py
scripts/measure_local_quantized_model.py
scripts/generate_storyboard_assets.py
tests/*
```
