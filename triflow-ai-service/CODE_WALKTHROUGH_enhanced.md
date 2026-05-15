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

## 18. 请求进入项目后的逐文件、逐行目的说明

这一节专门回答“请求进入项目后，为什么会进入某个文件、执行某行代码、这些参数从哪里来、又传给谁”的问题。可以把一次请求理解成两段：第一段是服务启动阶段，第二段才是 HTTP 请求处理阶段。

### 18.1 服务启动阶段：`uvicorn app.main:app` 到 `app/main.py`

启动命令：

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

启动参数含义：

| 参数 | 示例值 | 作用 | 为什么需要 |
| --- | --- | --- | --- |
| `app.main:app` | `app.main:app` | 告诉 uvicorn 去导入 `app/main.py`，并读取里面名为 `app` 的对象 | FastAPI 应用对象必须暴露给 ASGI 服务器，uvicorn 才知道请求交给谁处理 |
| `--host` | `127.0.0.1` | 监听地址 | 本地联调只允许本机访问；Docker 中通常用 `0.0.0.0` |
| `--port` | `8001` | 监听端口 | Java 后端默认会访问 `http://127.0.0.1:8001/internal/ai/*` |

`app/main.py` 的执行目的：创建 FastAPI 应用，并把所有业务路由挂进去。

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `from fastapi import FastAPI` | 引入 FastAPI 应用类 | 后面需要 `FastAPI(...)` 创建 HTTP 应用对象 |
| `from app.api.router import api_router` | 引入总路由 | 所有 `/internal/ai/*` 接口都汇总在 `api_router` 中；不导入就没有业务接口 |
| `from app.core.config import get_settings` | 引入配置读取函数 | 应用标题、token、模型、向量库等配置都来自环境变量 |
| `def create_app() -> FastAPI:` | 定义应用工厂 | 把创建 app 的逻辑封装起来，方便测试和启动复用 |
| `settings = get_settings()` | 读取配置 | `settings.service_name` 会作为 Swagger 标题；更重要的是配置会被后续依赖容器复用 |
| `app = FastAPI(...)` | 创建 FastAPI 实例 | 这是整个服务的 HTTP 入口对象 |
| `title=settings.service_name` | 设置接口文档标题 | Swagger 页面显示服务名称，默认是 `Triflow AI Service` |
| `version="0.1.0"` | 设置服务版本 | 便于接口文档和部署识别当前版本 |
| `description=...` | 设置接口描述 | 便于 Swagger 中说明服务用途 |
| `app.include_router(api_router)` | 注册业务路由 | 没有这一行，请求即使打到 8001，也找不到 `/internal/ai/...` 路径 |
| `return app` | 返回创建好的 FastAPI 对象 | uvicorn 最终需要一个 ASGI app 来接收请求 |
| `app = create_app()` | 在模块加载时创建全局 app | `uvicorn app.main:app` 中冒号后的 `app` 就是这个变量 |

当浏览器或 Java 后端发起请求时，uvicorn 已经持有这个 `app` 对象。之后每个 HTTP 请求都会在这个对象内部匹配路由。

### 18.2 路由汇总阶段：`app/api/router.py`

这个文件的目的：把四个业务路由文件合并成一个总路由，再交给 `app/main.py` 注册。

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `from fastapi import APIRouter` | 引入路由容器 | FastAPI 用 `APIRouter` 管理一组接口 |
| `from app.api.routes.creator_assist import router as creator_assist_router` | 导入创作者辅助路由 | 让 `/internal/ai/creator-assist` 被总路由识别 |
| `from app.api.routes.npc import router as npc_router` | 导入 NPC 回复路由 | 让 `/internal/ai/npc/respond` 被总路由识别 |
| `from app.api.routes.memory import router as memory_router` | 导入记忆写入路由 | 让 `/internal/ai/memory/upsert` 被总路由识别 |
| `from app.api.routes.consistency import router as consistency_router` | 导入一致性检查路由 | 让 `/internal/ai/consistency/check` 被总路由识别 |
| `api_router = APIRouter()` | 创建总路由容器 | 后续把多个业务 router 挂到这个容器上 |
| `api_router.include_router(...)` | 注册某个业务 router | FastAPI 匹配请求路径时，才能找到具体接口函数 |

注意：导入这些 route 文件时，文件里的 `router = APIRouter(...)` 和 `@router.post(...)` 装饰器也会执行。也就是说，路由表是在启动阶段就注册好的，不是等请求来了才临时创建。

### 18.3 请求鉴权与依赖注入：`app/api/deps.py`

这个文件的目的：处理所有接口通用逻辑，主要是内部 token 校验和取得服务容器。

#### `require_internal_service_token(...)`

```python
def require_internal_service_token(
    x_internal_service_token: str | None = Header(default=None, alias="X-Internal-Service-Token"),
    settings: Settings = Depends(get_settings),
) -> None:
```

参数说明：

| 参数 | 来源 | 类型 | 作用 | 为什么需要 |
| --- | --- | --- | --- | --- |
| `x_internal_service_token` | HTTP Header `X-Internal-Service-Token` | `str | None` | 接收 Java 后端传来的内部调用 token | AI 服务不是公开接口，需要确认请求来自可信后端 |
| `Header(default=None, alias="X-Internal-Service-Token")` | FastAPI 依赖声明 | - | 告诉 FastAPI 从请求头取值，而不是从 body 或 query 取值 | Python 变量名不能写连字符，所以用 alias 对应真实 header 名 |
| `settings` | `Depends(get_settings)` | `Settings` | 读取配置中的 `internal_service_token` | 允许 `.env` 修改 token，不写死在代码中 |

关键代码解释：

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `if x_internal_service_token != settings.internal_service_token:` | 比较请求 token 和服务配置 token | 防止前端、浏览器或外部系统直接绕过 Java 后端调用 AI 服务 |
| `raise HTTPException(status_code=401, ...)` | token 错误时直接返回 401 | 鉴权失败时不应继续进入业务逻辑，也不应调用模型或写入记忆 |

#### `get_container()`

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `return get_service_container()` | 返回全局服务容器 | route 层不直接 new service，而是统一从容器拿，保证依赖复用 |

### 18.4 服务容器装配：`app/core/dependencies.py`

这个文件的目的：把业务服务、模型注册表、记忆存储、向量存储组装成一组可以复用的对象。

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `@dataclass(frozen=True)` | 定义不可变容器 | 容器创建后不应被运行时随意改动 |
| `class ServiceContainer:` | 保存四个对外业务 service | route 层只要拿到 container，就可以调用对应 service |
| `@lru_cache(maxsize=1)` | 缓存容器 | 避免每次请求都重新创建 memory store、vector store、模型适配器 |
| `settings = get_settings()` | 读取环境配置 | 后续根据配置决定 provider、token、模型名、向量库类型 |
| `vector_store = create_vector_store(settings)` | 创建向量存储 | RAG 检索和记忆写入都依赖向量库；默认是内存实现 |
| `memory_store = RedisMemoryStore()` | 创建热记忆存储 | NPC 最近对话记忆需要快速读取；当前是内存占位实现 |
| `RetrievalService(...)` | 创建检索服务 | 封装创作者检索和 NPC 检索逻辑，避免 service 直接操作向量库 |
| `ConsistencyService()` | 创建一致性服务 | NPC 回复和独立一致性接口都要复用防剧透检查 |
| `ModelAdapterRegistry(...)` | 创建模型适配器注册表 | 根据 provider 选择 qwen 或 llama 适配器 |
| `CreatorAssistService(...)` | 创建创作者辅助服务 | 处理 `/creator-assist` 业务链路 |
| `MemoryService(...)` | 创建记忆服务 | 处理 `/memory/upsert` 以及 NPC 自动记忆写入 |
| `NpcInteractionService(...)` | 创建 NPC 对话服务 | 处理 `/npc/respond` 主链路 |
| `return ServiceContainer(...)` | 返回完整容器 | 让 API route 可以通过 `container.xxx_service` 调用业务逻辑 |

关键点：因为 `get_service_container()` 被 `@lru_cache(maxsize=1)` 缓存，内存版热记忆和内存版向量库会在同一个进程内保留。服务重启后，这些内存数据会消失。

## 19. 四个 HTTP 接口的请求路径、参数和逐文件执行原因

### 19.1 公共请求头参数

所有业务接口都需要这个请求头：

| 参数 | 位置 | 必填 | 示例 | 代码中在哪里使用 | 作用 |
| --- | --- | --- | --- | --- | --- |
| `X-Internal-Service-Token` | Header | 是 | `dev-internal-token` | `app/api/deps.py::require_internal_service_token()` | 内部服务鉴权 |

如果请求头缺失或值不等于 `.env` 中的 `TRIFLOW_INTERNAL_SERVICE_TOKEN`，请求会在进入具体业务函数前被 FastAPI 依赖拦截，直接返回 401。

### 19.2 创作者辅助：`POST /internal/ai/creator-assist`

进入文件顺序：

```text
app/main.py
  -> app/api/router.py
  -> app/api/routes/creator_assist.py
  -> app/api/deps.py
  -> app/core/dependencies.py
  -> app/services/creator_assist_service.py
  -> app/retrieval/retrieval_service.py
  -> app/adapters/registry.py
  -> app/services/creator_tool_orchestrator.py
  -> app/tools/creator_tool_registry.py
  -> app/tools/script_create_tools.py / role_tools.py / clue_tools.py / plot_tools.py / playability_tools.py
  -> app/adapters/openai_compatible_adapter.py
  -> app/schemas/creator_assist.py
```

#### 请求参数：`CreatorAssistRequest`

| 参数 | 类型 | 必填 | 示例 | 后续用途 |
| --- | --- | --- | --- | --- |
| `scriptId` | `str | None` | 否 | `script_demo_001` | 标识剧本；当前主要作为业务上下文保留 |
| `scriptVersionId` | `str | None` | 否 | `v1` | 标识剧本版本；当前主要作为业务上下文保留 |
| `assistType` | `str` | 是 | `GENERATE`、`REWRITE` | 描述辅助类型，会进入模型 prompt 的业务语境 |
| `scene` | `str | None` | 否但强烈建议 | `SCRIPT_CREATE`、`ROLE_EDITOR`、`CLUE_EDITOR`、`PLOT_EDITOR`、`PLAYABILITY_EVALUATION` | 决定走哪条工具流水线，是创作者接口最关键的分流参数 |
| `contextPayload` | `dict` | 否 | `{ "currentDraft": {...} }` | 前端当前页面数据；不同 scene 会读取不同字段 |
| `worldType` | `str` | 是 | `国风悬疑` | 用于检索国风知识，也进入模型提示词 |
| `sourceText` | `str | None` | 否 | `玩家已完成第一幕草稿...` | 给模型的原始上下文文本 |
| `instruction` | `str` | 是 | `帮我补全主档摘要` | 用户本次希望 AI 做什么；用于检索和生成 |
| `constraints` | `list[str]` | 否 | `["不要剧透结局"]` | 生成约束，会进入 prompt |

`contextPayload` 常见结构：

| `scene` | 建议传入的 `contextPayload` 字段 | 代码读取位置 | 作用 |
| --- | --- | --- | --- |
| `SCRIPT_CREATE` | `currentDraft.title/theme/worldType/summary/playerCountMin/playerCountMax/expectedDurationMinutes` | `script_create_tools.py` | 告诉模型当前主档已有内容，避免重新发散 |
| `ROLE_EDITOR` | `currentRole.roleType/publicSetting/privateSetting/speakingStyle/goals/taboos` | `role_tools.py` | 让模型围绕当前角色设定补全，而不是生成无关角色 |
| `CLUE_EDITOR` | `currentClue.title/revealStageId/visibilityRule/verifyRule` | `clue_tools.py` | 让模型围绕当前线索补全揭示和验证规则 |
| `PLOT_EDITOR` | `nodes`、`branches`、`operationMode`、`targetNodeId`、`insertAfterToNodeId` | `plot_tools.py` | 让模型知道已有剧情节点、分支以及本次是追加、插入还是重写 |
| `PLAYABILITY_EVALUATION` | `script`、`workspace.roles/nodes/branches/clues` | `playability_tools.py` | 本地规则评估剧本是否可玩，不调用模型 |

#### `app/api/routes/creator_assist.py` 逐行目的

| 代码 | 参数来源 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `router = APIRouter(prefix="/internal/ai", tags=[...], dependencies=[Depends(require_internal_service_token)])` | 固定配置 + 鉴权依赖 | 创建带统一前缀和鉴权的路由组 | 避免每个接口重复写 `/internal/ai` 和 token 校验 |
| `@router.post("/creator-assist", response_model=CreatorAssistResponse)` | URL 路径 + 响应模型 | 声明 POST 接口和返回结构 | FastAPI 根据它把请求映射到 `creator_assist()`，并校验返回 JSON |
| `request: CreatorAssistRequest` | HTTP JSON body | 把请求体解析成 Pydantic 对象 | 后续代码使用 `request.scene`、`request.instruction` 等字段，不需要手动解析 JSON |
| `container: ServiceContainer = Depends(get_container)` | FastAPI 依赖系统 | 取得服务容器 | route 层不直接实例化业务服务，保持职责单一 |
| `return container.creator_assist_service.assist(request)` | `request` + 容器中的 service | 转交给创作者业务服务 | route 只做 HTTP 转发，业务逻辑集中在 service 层 |

#### `app/services/creator_assist_service.py` 逐行目的

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `retrieved = self.retrieval_service.retrieve_for_creator(request)` | `request.worldType`、`request.instruction` | 查找国风知识证据 | 让生成结果不只依赖用户一句话，而是有风格和设定依据 |
| `EvidenceRef(...) for item in retrieved` | 检索结果 `RetrievedEvidence` | 转成 API 统一证据引用结构 | API 响应和模型提示都使用 `EvidenceRef`，降低内部模型外泄 |
| `adapter = self.model_registry.resolve()` | 默认 provider 配置 | 选择模型适配器 | 当前接口没有单独 provider 字段，所以使用默认模型 |
| `execution = self.tool_orchestrator.assist(request, evidence_refs, adapter)` | 请求、证据、模型适配器 | 执行 scene 对应工具链 | 不同页面需要不同字段校验和风险提示，不能全部裸调模型 |
| `CreatorAssistResponse(...)` | 工具链输出 | 组装返回体 | 保证前端收到固定字段：建议、风险、结构化 payload、置信度等 |
| `requestId=f"ai_req_{uuid4().hex}"` | 自动生成 | 生成请求追踪 ID | 便于日志、联调、前端定位某次 AI 结果 |

#### `app/retrieval/retrieval_service.py::retrieve_for_creator()`

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `collection_name="guofeng_knowledge"` | 固定集合名 | 指定检索国风知识库 | 创作者辅助需要风格知识，不应查对局记忆 |
| `query=f"{request.worldType} {request.instruction}"` | `worldType` + `instruction` | 拼出检索文本 | 世界观决定风格，用户指令决定问题方向，合起来更准确 |
| `limit=3` | 固定值 | 最多返回 3 条证据 | 控制 prompt 长度，避免塞入太多无关证据 |
| `if evidence: return evidence` | 检索结果 | 有结果就使用真实证据 | 优先使用向量库内容 |
| `return [RetrievedEvidence(...)]` | fallback 证据 | 无结果时返回默认国风提醒 | 即使没有知识库，也给模型一个保守的风格边界 |

#### `app/services/creator_tool_orchestrator.py` 与工具注册表

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `tools = self.registry.resolve(request.scene)` | `request.scene` | 查找对应工具流水线 | `scene` 决定当前是主档、角色、线索、剧情还是可玩性评估 |
| `if not tools: adapter.generate_creator_assist(...)` | 没匹配到 scene | 走通用模型生成 | 保证未知 scene 也有结果，而不是直接报错 |
| `context = CreatorToolContext(...)` | 请求、证据、适配器 | 创建流水线共享上下文 | 多个工具需要共享中间结果，如 prepared_request、raw_assist、risk_notes |
| `for tool in tools: tool.run(context)` | 工具列表 | 按顺序执行工具 | 先整理上下文，再调用模型，再校验字段，再生成风险提示 |
| `return CreatorAssistExecutionResult(...)` | context 中的结果 | 汇总工具输出 | service 层只关心统一结果，不关心每个工具细节 |

`CreatorToolRegistry.resolve(scene)` 的分流：

| `scene` | 工具执行顺序 | 为什么这样排 |
| --- | --- | --- |
| `SCRIPT_CREATE` | 格式化当前主档 -> 调模型 -> 校验主档字段 -> 风险提示 | 先限制模型只补主档，再保证 title/summary/人数/时长字段可用 |
| `ROLE_EDITOR` | 格式化当前角色 -> 调模型 -> 校验角色字段 -> 风险提示 | 角色生成必须保留角色类型、公开/私有设定和说话风格 |
| `CLUE_EDITOR` | 格式化当前线索 -> 调模型 -> 校验线索字段 -> 风险提示 | 线索必须有揭示阶段、可见性规则和验证规则 |
| `PLOT_EDITOR` | 格式化节点分支 -> 调模型 -> 校验剧情字段 -> 合并保护 -> 风险提示 | 剧情编辑最容易覆盖已有节点，所以需要合并保护 |
| `PLAYABILITY_EVALUATION` | 本地规则评估 | 这是发布前检查，不需要模型，也不应受模型随机性影响 |

### 19.3 NPC 回复：`POST /internal/ai/npc/respond`

进入文件顺序：

```text
app/main.py
  -> app/api/router.py
  -> app/api/routes/npc.py
  -> app/api/deps.py
  -> app/core/dependencies.py
  -> app/services/npc_service.py
  -> app/retrieval/retrieval_service.py
  -> app/services/npc_tool_orchestrator.py
  -> app/tools/npc_tool_registry.py
  -> app/tools/npc_tools.py
  -> app/adapters/registry.py
  -> app/adapters/openai_compatible_adapter.py
  -> app/services/consistency_service.py
  -> app/services/memory_service.py
  -> app/memory/redis_memory_store.py
  -> app/retrieval/in_memory_vector_store.py 或 app/retrieval/milvus_vector_store.py
  -> app/schemas/npc.py
```

#### 请求参数：`NpcRespondRequest`

| 参数 | 类型 | 必填 | 示例 | 后续用途 |
| --- | --- | --- | --- | --- |
| `sessionId` | `str` | 是 | `sess_001` | 检索和写入本局记忆；一致性检查也使用 |
| `roomId` | `str` | 是 | `room_ancestral_hall` | 写入记忆 tag，区分房间上下文 |
| `scriptId` | `str` | 是 | `script_demo_001` | 检索剧本级记忆 `script_memory`，写入记忆 tag |
| `scriptVersionId` | `str` | 是 | `v1` | 标识版本上下文，目前主要保留给后续扩展 |
| `npcRoleId` | `str` | 是 | `npc_old_accountant` | 角色卡 fallback 证据和模型扮演对象 |
| `playerAction` | `dict` | 是 | `{ "actionType": "SPEAK", "content": "接下来查什么？" }` | NPC 工具识别玩家动作、意图、文本和 sourceEventId |
| `hardState` | `dict` | 是 | `{ "currentStageId": "STAGE-OPENING", "visibleClues": [] }` | 防剧透、一致性检查、阶段判断、可见线索匹配 |
| `recentContext` | `list[dict]` | 否 | 最近几轮对话 | 进入模型 prompt，帮助回复保持上下文 |
| `retrievalPolicy` | `dict` | 否 | `{ "limit": 3 }` | 当前代码暂未显式读取，预留给后续检索策略扩展 |
| `outputConstraint` | `dict` | 否 | `{ "provider": "qwen", "includeNextStepInReply": true }` | 指定模型 provider、是否在回复中带下一步、工具链会写入 toolkit |

`playerAction` 常用字段：

| 字段 | 示例 | 代码中用途 |
| --- | --- | --- |
| `content` | `账房老仆，你昨夜看见了谁？` | `_resolve_player_text()` 优先读取，作为玩家文本 |
| `text` | `我要检查账册` | `content` 为空时使用 |
| `actionType` | `SPEAK`、`INSPECT`、`USE_CLUE` | `_resolve_action_type()` 判断玩家动作 |
| `clientActionId` | `act_001` | 写入记忆时作为 `sourceEventId` |

`hardState` 常用字段：

| 字段 | 示例 | 代码中用途 |
| --- | --- | --- |
| `sessionStatus` | `RUNNING`、`ENDED` | `ConsistencyService` 判断结束局是否继续推进 |
| `currentStageId` | `STAGE-OPENING` | 一致性检查、记忆 tag、阶段判断 |
| `currentStageName` | `开场搜证` | NPC 策略生成阶段化话术 |
| `visibleClues` | `[ {"title": "旧账册"} ]` 或 `["旧账册"]` | 工具匹配玩家提到的已公开线索；service 会兼容字符串形式 |
| `hiddenClueNames` | `["密信真名"]` | 一致性检查：回复中出现隐藏线索名就拦截 |
| `branchState` | `{...}` | 一致性检查请求参数，预留分支状态检查 |
| `targetNpcProfile` | `{ "roleName": "账房老仆", "goals": [] }` | NPC 工具生成更贴合角色的 fallback 口吻 |

`outputConstraint` 常用字段：

| 字段 | 示例 | 代码中用途 |
| --- | --- | --- |
| `provider` | `qwen`、`llama` | `model_registry.resolve(provider)` 选择模型适配器 |
| `includeNextStepInReply` | `true`、`false`、`"true"` | `_ensure_npc_next_step_cue()` 决定是否追加“下一步”提示 |
| `toolkit` | 工具自动写入 | `NpcRequestEnricherTool` 注入，模型 prompt 和 fallback 都依赖它 |

#### `app/api/routes/npc.py` 逐行目的

| 代码 | 参数来源 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `router = APIRouter(prefix="/internal/ai", ..., dependencies=[Depends(require_internal_service_token)])` | 固定配置 + 鉴权依赖 | 创建 NPC 路由组 | 所有 NPC 请求必须先过内部 token 校验 |
| `@router.post("/npc/respond", response_model=NpcRespondResponse)` | URL + 响应模型 | 声明 NPC 回复接口 | FastAPI 用它匹配 `POST /internal/ai/npc/respond` |
| `request: NpcRespondRequest` | HTTP JSON body | 校验并封装请求体 | 后续代码用对象属性访问字段，避免手写 JSON 校验 |
| `container: ServiceContainer = Depends(get_container)` | 依赖注入 | 取得服务容器 | NPC route 不直接创建模型、记忆和检索对象 |
| `return container.npc_interaction_service.respond(request)` | 请求对象 | 进入 NPC 主业务服务 | NPC 的检索、工具、模型、一致性、记忆都在 service 层完成 |

#### `app/services/npc_service.py` 逐行目的

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `evidence_refs = self.retrieval_service.retrieve_for_npc(request)` | `sessionId`、`scriptId`、`playerAction` | 检索 NPC 回复需要的证据 | NPC 不能凭空回答，要参考剧本记忆、对局记忆和热记忆 |
| `prepared = self.tool_orchestrator.prepare(request, evidence_refs)` | 原始请求 + 证据 | 规范化玩家动作并注入 reply policy | 在调用模型前先判断玩家到底是在问、查、出示线索还是要推进提示 |
| `prepared_request = prepared.request` | 工具增强后的请求 | 获取带 toolkit 的请求 | 模型 prompt 和 fallback 都会读取 `outputConstraint.toolkit` |
| `provider = request.outputConstraint.get("provider")` | 请求 body | 读取指定模型 provider | 允许某次 NPC 请求临时指定 qwen 或 llama |
| `adapter = self.model_registry.resolve(provider)` | provider | 选择模型适配器 | 屏蔽不同模型实现差异，service 只调用统一接口 |
| `generated = adapter.generate_npc_reply(prepared_request, evidence_refs)` | 增强请求 + 证据 | 生成 NPC 回复 | 真实模型可用时调用模型，不可用时 fallback |
| `normalized_visible_clues = self._normalize_visible_clues(...)` | `hardState.visibleClues` | 兼容字符串线索和字典线索 | 一致性检查需要统一格式，避免前端传字符串时报错 |
| `ConsistencyCheckRequest(...)` | NPC 生成结果 + hardState | 构造一致性检查请求 | 返回给玩家前必须检查是否泄露隐藏线索或状态冲突 |
| `consistency = self.consistency_service.check(...)` | 一致性请求 | 执行防剧透检查 | 这是 NPC 回复返回前的安全阀 |
| `if not consistency.passed ...` | 检查结果 | 一致性失败则改用 fallback 回复 | 不能把违规模型回复返回给玩家 |
| `else: self._persist_memory_candidates(...)` | 通过检查才写 | 写入 NPC 记忆候选 | 只有安全回复才进入记忆，避免把违规内容沉淀到后续轮次 |
| `NpcRespondResponse(...)` | 回复、动作、记忆、证据 | 组装接口返回 | 前端和 Java 后端需要固定结构来渲染 NPC 反馈 |

#### `app/retrieval/retrieval_service.py::retrieve_for_npc()`

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `query_text = str(request.playerAction.get("text") or request.playerAction.get("actionType") or "")` | `playerAction.text/actionType` | 构造检索查询词 | 用玩家本轮行为去查相关记忆 |
| `search(collection_name="script_memory", filters={"scriptId": request.scriptId})` | `scriptId` | 查剧本级记忆 | 找到与当前剧本相关的长期背景信息 |
| `search(collection_name="plot_memory", filters={"sessionId": request.sessionId})` | `sessionId` | 查本局对局记忆 | 找到本场游戏已经发生过的事实 |
| `memory_store.list_recent(request.sessionId, limit=self.recent_limit)` | `sessionId` + 配置 limit | 读取最近热记忆 | 让 NPC 记得刚刚发生的内容 |
| `EvidenceRef(...) for hit in ...` | 向量检索结果 | 统一证据格式 | 后续模型 prompt 和 API 响应共用 |
| `for memory in recent_memories[:2]` | 热记忆 | 把最近两条热记忆加入证据 | 控制上下文长度，同时保留短期记忆 |
| `if evidence_refs: return evidence_refs` | 证据列表 | 有证据就返回 | 优先使用真实记忆 |
| `return [EvidenceRef(source="role_card", ...)]` | fallback 证据 | 无证据时返回角色卡保守提醒 | 防止模型无依据乱编 |

#### `app/tools/npc_tools.py` 三段 NPC 工具为什么要执行

| 工具 | 输入参数 | 输出到哪里 | 为什么要执行 |
| --- | --- | --- | --- |
| `NpcActionNormalizerTool` | `playerAction`、`hardState.visibleClues` | `context.normalized_action` | 把玩家原始输入整理成 `actionType`、`playerText`、`intent`、`matchedClueTitles` |
| `NpcReplyPolicyTool` | `normalized_action`、`hardState.currentStageName/currentStageId`、`targetNpcProfile` | `context.reply_policy` | 生成本轮回复目标、允许引用线索、fallback 回复和场景动作 |
| `NpcRequestEnricherTool` | 原始请求 + `normalized_action` + `reply_policy` | `prepared_request.outputConstraint.toolkit` | 把工具结果塞回请求，让模型和 fallback 都能遵守安全边界 |

关键参数流动：

```text
playerAction.content/text
  -> _resolve_player_text()
  -> normalizedAction.playerText
  -> replyPolicy.fallbackReplyText
  -> 模型 prompt / fallback 回复

hardState.visibleClues
  -> _read_visible_clues()
  -> matchedClueTitles / allowedClueTitles
  -> 防止 NPC 引用未公开线索

outputConstraint.provider
  -> ModelAdapterRegistry.resolve(provider)
  -> qwen 或 llama 适配器

outputConstraint.includeNextStepInReply
  -> _ensure_npc_next_step_cue()
  -> 决定是否在回复末尾追加“下一步：...”
```

### 19.4 记忆写入：`POST /internal/ai/memory/upsert`

进入文件顺序：

```text
app/main.py
  -> app/api/router.py
  -> app/api/routes/memory.py
  -> app/api/deps.py
  -> app/core/dependencies.py
  -> app/services/memory_service.py
  -> app/memory/redis_memory_store.py
  -> app/retrieval/in_memory_vector_store.py 或 app/retrieval/milvus_vector_store.py
  -> app/schemas/memory.py
```

#### 请求参数：`MemoryUpsertRequest`

| 参数 | 类型 | 必填 | 示例 | 后续用途 |
| --- | --- | --- | --- | --- |
| `sessionId` | `str` | 是 | `sess_001` | 热记忆分组、向量库过滤条件 |
| `memoryType` | `str` | 是 | `ROLE_MEMORY`、`CLUE_VERIFICATION`、`PROGRESS_HINT` | 标识记忆类型，供后续检索和策略判断 |
| `sourceEventId` | `str | None` | 否 | `act_001` | 标识这条记忆来源于哪次玩家动作或事件 |
| `summaryText` | `str` | 是 | `玩家出示旧账册，NPC 建议核对更点。` | 记忆正文，写入热记忆和向量库 |
| `tags` | `list[str]` | 否 | `["npc", "stage:STAGE-OPENING"]` | 检索和人工排查时的标签 |
| `importance` | `float` | 否 | `0.7` | 记忆重要性，当前写入保存，后续可用于排序扩展 |

#### `app/services/memory_service.py` 逐行目的

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `record = self.memory_store.append(...)` | `sessionId`、`memoryType`、`summaryText`、`tags`、`importance`、`sourceEventId` | 写入热记忆 | NPC 最近几轮对话需要快速读取，不必每次都走向量搜索 |
| `metadata={"sourceEventId": request.sourceEventId}` | `sourceEventId` | 保存来源事件 | 方便后续追踪这条记忆来自哪次玩家行为 |
| `self.vector_store.upsert(collection_name="plot_memory", text=request.summaryText, metadata={...})` | 记忆正文和元数据 | 写入向量库 | 下一轮 NPC 可以通过语义检索找回这条记忆 |
| `metadata.sessionId` | `sessionId` | 向量库过滤条件 | NPC 检索时只查当前对局记忆，避免串局 |
| `metadata.memoryType` | `memoryType` | 标识记忆类型 | 方便后续按记忆类型筛选或解释 |
| `metadata.tags` | `tags` | 保存标签 | 增强检索和排查能力 |
| `MemoryUpsertResponse(memoryId=record.memory_id, ...)` | 热记忆记录 | 返回写入结果 | 调用方可知道写入成功以及生成的记忆 ID |

### 19.5 一致性检查：`POST /internal/ai/consistency/check`

进入文件顺序：

```text
app/main.py
  -> app/api/router.py
  -> app/api/routes/consistency.py
  -> app/api/deps.py
  -> app/core/dependencies.py
  -> app/services/consistency_service.py
  -> app/schemas/consistency.py
```

#### 请求参数：`ConsistencyCheckRequest`

| 参数 | 类型 | 必填 | 示例 | 后续用途 |
| --- | --- | --- | --- | --- |
| `sessionId` | `str` | 是 | `sess_001` | 标识本次检查所属对局 |
| `candidateReply` | `str` | 是 | `我昨夜看见了密信真名。` | 待检查的模型回复文本 |
| `hardState` | `dict` | 是 | `{ "sessionStatus": "RUNNING", "hiddenClueNames": ["密信真名"] }` | 判断是否结束局、是否泄露隐藏线索、当前阶段等 |
| `visibleClues` | `list[dict]` | 否 | `[ {"title": "旧账册"} ]` | 当前已公开线索，预留更精细检查 |
| `branchState` | `dict` | 否 | `{...}` | 当前分支状态，预留分支一致性检查 |
| `checkMode` | `str` | 否 | `PRE_RETURN` | 表示检查发生在返回前；当前默认值 |

#### `app/services/consistency_service.py` 逐行目的

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `issues: list[str] = []` | 无 | 初始化问题列表 | 所有检查问题都汇总到这里，最终返回给调用方 |
| `session_status = str(request.hardState.get("sessionStatus", "")).upper()` | `hardState.sessionStatus` | 读取并标准化会话状态 | 统一比较 `ENDED`、`FINISHED` 等状态 |
| `hidden_clue_names = request.hardState.get("hiddenClueNames", [])` | `hardState.hiddenClueNames` | 读取隐藏线索名 | 检查候选回复是否剧透 |
| `current_stage_id = str(request.hardState.get("currentStageId", "")).upper()` | `hardState.currentStageId` | 读取当前阶段 | 开场阶段不应直接出现终局信息 |
| `if not request.candidateReply.strip()` | `candidateReply` | 检查空回复 | 空回复不能返回给玩家 |
| `if session_status in CLOSED_SESSION_STATUSES` | `sessionStatus` | 判断结束局 | 游戏结束后不能继续推进剧情 |
| `if any(hidden_clue_name in request.candidateReply ...)` | `hiddenClueNames` + `candidateReply` | 检查隐藏线索泄露 | 未解锁线索出现在回复中就是状态冲突 |
| `if current_stage_id == "STAGE-OPENING" and "结局" in request.candidateReply` | 阶段 + 回复 | 检查开场终局剧透 | 防止一开始就透露结局 |
| `passed = not issues` | 问题列表 | 得出是否通过 | 没问题才可返回原回复 |
| `fallback_reply = ...` | 检查结果 | 生成保守回复 | 不通过时给前端一个可展示的安全文本 |
| `ConsistencyCheckResponse(...)` | 检查结果 | 返回结构化结果 | route 层直接把它序列化为 JSON |

## 20. 模型适配器、fallback 和参数流向

### 20.1 `app/adapters/registry.py`

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `self.default_provider = default_provider` | `.env` 中 `TRIFLOW_DEFAULT_MODEL_PROVIDER` | 保存默认模型提供方 | 请求没有指定 provider 时使用 |
| `"qwen": QwenAdapter(settings=settings)` | `Settings` | 注册 qwen 适配器 | 支持通义千问 OpenAI-compatible 接口 |
| `"llama": LlamaAdapter(settings=settings)` | `Settings` | 注册 llama 适配器 | 支持本地或其他 Llama OpenAI-compatible 接口 |
| `candidate = provider or self.default_provider` | 请求中的 provider 或默认配置 | 选择候选 provider | NPC 请求可以覆盖默认 provider |
| `return self._adapters.get(candidate, self._adapters[self.default_provider])` | 候选 provider | 返回适配器 | provider 写错时回退默认值，保证服务不因小错误崩溃 |

### 20.2 `app/adapters/openai_compatible_adapter.py`

真实模型调用前需要满足：

| 参数 | 来源 | 用途 |
| --- | --- | --- |
| `settings.openai_base_url` | `TRIFLOW_OPENAI_BASE_URL` | OpenAI-compatible 服务地址 |
| `settings.openai_api_key` | `TRIFLOW_OPENAI_API_KEY` | 模型服务 key |
| `self.model_name` | `TRIFLOW_QWEN_MODEL` 或 `TRIFLOW_LLAMA_MODEL` | 模型名称 |
| `settings.openai_timeout_seconds` | `TRIFLOW_OPENAI_TIMEOUT_SECONDS` | 请求超时时间 |
| `settings.openai_temperature` | `TRIFLOW_OPENAI_TEMPERATURE` | 生成随机性 |

关键代码为什么执行：

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `_is_configured()` | 判断 base URL、API key、模型名是否齐全 | 不齐全时不调用外部模型，直接 fallback，保证本地演示可运行 |
| `_get_client()` | 懒加载 OpenAI client | 第一次真实调用时才创建 client，避免启动阶段因为模型配置失败而崩溃 |
| `_chat(prompt, response_format=None)` | 统一调用 Chat Completions | 所有 provider 都走 OpenAI-compatible 协议，屏蔽模型差异 |
| `messages=[system, user]` | 构造模型消息 | system 约束模型身份，user 放业务 prompt |
| `model=self.model_name` | 选择具体模型 | qwen 和 llama 子类只需要提供不同 `model_name` |
| `temperature=settings.openai_temperature` | 控制随机性 | 剧本杀生成需要稳定，默认温度较低 |
| `response_format` | JSON schema 格式约束 | 剧情、角色、线索等结构化生成需要尽量返回合法 JSON |
| `_chat_with_response_format_fallback()` | schema 请求失败时退回普通请求 | 有些 OpenAI-compatible 服务不支持 `response_format`，不能因此整个接口失败 |
| `_normalize_model_output()` | 清理 `<think>`、Markdown 代码块等 | 本地模型可能输出额外格式，清理后更容易 JSON 解析 |
| `_try_parse_json()` | 解析模型输出 | 能解析成 JSON 才能填入结构化字段 |
| `_fallback_*()` | 本地兜底 | 模型不可用、超时或输出不合格时仍返回可用结果 |

NPC 回复中 `memory_candidates` 的参数流向：

```text
模型输出 memory_candidates
  -> MemoryCandidate(summaryText, memoryType, importance, tags)
  -> _normalize_npc_memory_candidates()
  -> NpcInteractionService._persist_memory_candidates()
  -> MemoryService.upsert()
  -> RedisMemoryStore.append() + VectorStore.upsert("plot_memory")
```

如果模型没有返回记忆候选，`_normalize_npc_memory_candidates()` 会根据 `sceneAction.actionType` 自动生成一条默认记忆，确保下一轮对话仍然能延续上下文。

## 21. 向量库和热记忆参数说明

### 21.1 `VectorStore.upsert(collection_name, text, metadata)`

| 参数 | 示例 | 作用 |
| --- | --- | --- |
| `collection_name` | `plot_memory`、`script_memory`、`guofeng_knowledge` | 决定写入哪个逻辑集合 |
| `text` | `玩家出示旧账册...` | 被检索的正文 |
| `metadata` | `{ "sessionId": "sess_001" }` | 过滤和解释用的结构化信息 |

### 21.2 `VectorStore.search(collection_name, query, limit, filters)`

| 参数 | 示例 | 作用 |
| --- | --- | --- |
| `collection_name` | `plot_memory` | 决定查哪个集合 |
| `query` | `旧账册` | 查询文本 |
| `limit` | `2`、`3` | 限制返回数量 |
| `filters` | `{ "sessionId": "sess_001" }` | 只返回满足元数据条件的结果，防止跨剧本或跨对局污染 |

### 21.3 内存向量库：`app/retrieval/in_memory_vector_store.py`

| 代码 | 执行目的 | 为什么要执行 |
| --- | --- | --- |
| `self._collections = defaultdict(list)` | 用内存字典保存多个集合 | 本地演示不依赖外部 Milvus |
| `vector_id = f"vec_{uuid4().hex}"` | 生成向量记录 ID | 后续证据引用需要唯一 ID |
| `self._collections[collection_name].append(...)` | 保存文本和元数据 | 让后续 `search()` 可以查到 |
| `filters = filters or {}` | 兼容未传过滤条件 | 没有 filters 时也能正常查询 |
| `if any(metadata.get(key) != value for key, value in filters.items())` | 应用过滤条件 | 防止不同 session 或 script 的记忆串用 |
| `score = self._score(query, item["text"])` | 计算简易相似度 | 内存版没有 embedding，用文本重叠近似检索 |
| `matches.sort(..., reverse=True)` | 按分数降序 | 最相关证据优先进入模型 prompt |
| `return matches[:limit]` | 截断结果 | 控制上下文长度 |

### 21.4 热记忆：`app/memory/redis_memory_store.py`

| 代码 | 参数 | 执行目的 | 为什么要执行 |
| --- | --- | --- | --- |
| `self._records: dict[str, list[MemoryRecord]] = defaultdict(list)` | 无 | 按 session 保存热记忆 | 同一个对局的最近记忆要放在一起 |
| `MemoryRecord(...)` | 记忆参数 | 构造内部记忆记录 | 比直接 dict 更清晰，字段固定 |
| `memory_id=f"mem_{uuid4().hex}"` | 自动生成 | 生成记忆 ID | 后续证据引用和排查需要唯一标识 |
| `self._records[session_id].append(record)` | `sessionId` | 追加到当前 session | 下一轮 NPC 可读取 |
| `list(reversed(...))[:limit]` | `sessionId`、`limit` | 返回最近 N 条 | 最近记忆对当前对话影响最大 |

## 22. 一次 NPC 请求的完整参数流示例

示例请求：

```json
{
  "sessionId": "sess_demo_001",
  "roomId": "room_accounting",
  "scriptId": "script_lamp_shadow",
  "scriptVersionId": "v1",
  "npcRoleId": "npc_old_accountant",
  "playerAction": {
    "clientActionId": "act_1001",
    "actionType": "SPEAK",
    "content": "账房老仆，接下来该查什么？"
  },
  "hardState": {
    "sessionStatus": "RUNNING",
    "currentStageId": "STAGE-OPENING",
    "currentStageName": "开场搜证",
    "visibleClues": [
      { "clueId": "clue_old_book", "title": "旧账册" }
    ],
    "hiddenClueNames": ["密信真名"],
    "targetNpcProfile": {
      "roleName": "账房老仆",
      "publicSetting": "负责府中账册和库房钥匙"
    }
  },
  "recentContext": [],
  "retrievalPolicy": {},
  "outputConstraint": {
    "provider": "qwen",
    "includeNextStepInReply": true
  }
}
```

这个请求在代码中的流动：

1. `app/api/routes/npc.py` 把 JSON body 解析为 `NpcRespondRequest`。
2. `app/api/deps.py` 校验 `X-Internal-Service-Token`。
3. `NpcInteractionService.respond()` 读取整个 request。
4. `RetrievalService.retrieve_for_npc()` 用：
   - `playerAction.text/actionType` 作为查询文本；注意当前代码优先读 `text`，如果只传 `content`，检索 query 会退到 `actionType`。
   - `scriptId` 过滤 `script_memory`。
   - `sessionId` 过滤 `plot_memory`。
5. `NpcActionNormalizerTool` 用：
   - `playerAction.content/text` 得到玩家文本。
   - `hardState.visibleClues` 匹配玩家提到的线索。
   - 关键词判断 `intent=PROGRESS_REQUEST`。
6. `NpcReplyPolicyTool` 用：
   - `currentStageName/currentStageId` 生成阶段化话术。
   - `targetNpcProfile` 生成角色化 fallback。
   - `visibleClues` 生成 `allowedClueTitles`。
7. `NpcRequestEnricherTool` 把工具结果写入：

```json
{
  "outputConstraint": {
    "provider": "qwen",
    "includeNextStepInReply": true,
    "toolkit": {
      "normalizedAction": { "actionType": "SPEAK", "intent": "PROGRESS_REQUEST" },
      "replyPolicy": { "responseGoal": "GUIDE_PLAYER" }
    }
  }
}
```

8. `ModelAdapterRegistry.resolve("qwen")` 返回 `QwenAdapter`。
9. `OpenAICompatibleAdapter.generate_npc_reply()`：
   - 如果模型配置完整，就构造 prompt 调模型。
   - 如果模型配置不完整，就使用 `replyPolicy.fallbackReplyText`。
10. `ConsistencyService.check()` 用：
    - `candidateReply` 检查回复正文。
    - `hardState.hiddenClueNames` 检查是否出现隐藏线索。
    - `hardState.sessionStatus` 检查是否已结束。
    - `hardState.currentStageId` 检查开场是否泄露结局。
11. 一致性通过后，`_persist_memory_candidates()` 会补充标签：

```text
script:script_lamp_shadow
room:room_accounting
stage:STAGE-OPENING
```

12. `MemoryService.upsert()` 同时写入：
    - 热记忆：`RedisMemoryStore._records["sess_demo_001"]`
    - 向量库：`plot_memory` 集合，metadata 中带 `sessionId`、`memoryType`、`sourceEventId`、`tags`
13. 最终返回 `NpcRespondResponse`。

## 23. 现有代码中容易误解的参数点

| 参数或文件 | 容易误解点 | 正确理解 |
| --- | --- | --- |
| `TRIFLOW_AI_API_PREFIX` | 以为修改它就能改变接口前缀 | 当前 route 文件中 prefix 硬编码为 `/internal/ai`，该配置目前是预留项 |
| `redis_memory_store.py` | 以为必须启动 Redis | 当前实现是本地内存 `defaultdict(list)`，文件名只是表达热记忆语义 |
| `retrievalPolicy` | 以为已经控制检索数量和集合 | 当前 schema 接收该字段，但 `retrieve_for_npc()` 暂未读取，属于扩展预留 |
| `playerAction.content` 与 `playerAction.text` | 以为两个完全等价 | NPC 工具优先读 `content`，检索服务当前读 `text` 或 `actionType`；为增强检索，建议两者至少传一个，最好同步传文本 |
| `outputConstraint.toolkit` | 以为前端需要手动传 | 不需要，`NpcRequestEnricherTool` 会自动写入；前端只需要传 `provider`、`includeNextStepInReply` 等约束 |
| `visibleClues` | 只能传对象数组 | NPC service 已兼容字符串数组，但推荐传 `{clueId, title/name}` 对象，信息更完整 |
| `memory_candidates` | 只有模型返回才有 | 模型不返回时，adapter 会根据场景动作自动生成一条 fallback 记忆 |
| `PLAYABILITY_EVALUATION` | 以为会调用大模型 | 当前完全是本地规则工具，输出更稳定，适合发布前检查 |
| `operationMode` | 只影响前端 | 在 `PLOT_EDITOR` 中会影响剧情候选的合并风险提示，避免误覆盖节点 |

## 24. 接口调试时建议使用的最小参数

### 24.1 创作者主档生成最小请求

```json
{
  "assistType": "GENERATE",
  "scene": "SCRIPT_CREATE",
  "contextPayload": {
    "currentDraft": {
      "title": "灯影旧契",
      "theme": "国风悬疑",
      "worldType": "架空古风"
    }
  },
  "worldType": "架空古风",
  "sourceText": "",
  "instruction": "补全一个围绕旧契和府中账房疑案的主档摘要",
  "constraints": ["不要生成完整剧情幕次", "不要输出角色卡"]
}
```

### 24.2 NPC 回复最小请求

```json
{
  "sessionId": "sess_demo_001",
  "roomId": "room_demo",
  "scriptId": "script_demo",
  "scriptVersionId": "v1",
  "npcRoleId": "npc_demo",
  "playerAction": {
    "clientActionId": "act_demo_001",
    "actionType": "SPEAK",
    "text": "接下来该查什么？",
    "content": "接下来该查什么？"
  },
  "hardState": {
    "sessionStatus": "RUNNING",
    "currentStageId": "STAGE-OPENING",
    "currentStageName": "开场搜证",
    "visibleClues": ["旧账册"],
    "hiddenClueNames": []
  },
  "recentContext": [],
  "retrievalPolicy": {},
  "outputConstraint": {
    "provider": "qwen",
    "includeNextStepInReply": true
  }
}
```

### 24.3 记忆写入最小请求

```json
{
  "sessionId": "sess_demo_001",
  "memoryType": "PLOT_SUMMARY",
  "sourceEventId": "manual_001",
  "summaryText": "玩家确认旧账册与三更钥匙交接有关。",
  "tags": ["manual", "clue:旧账册"],
  "importance": 0.7
}
```

### 24.4 一致性检查最小请求

```json
{
  "sessionId": "sess_demo_001",
  "candidateReply": "此事我尚无确证，只能依公开线索谨慎作答。",
  "hardState": {
    "sessionStatus": "RUNNING",
    "currentStageId": "STAGE-OPENING",
    "hiddenClueNames": ["密信真名"]
  },
  "visibleClues": [],
  "branchState": {},
  "checkMode": "PRE_RETURN"
}
```
