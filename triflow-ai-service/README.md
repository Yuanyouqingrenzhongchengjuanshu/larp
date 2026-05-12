# Triflow AI Service

`triflow-ai-service` 是“沉浸式国风剧本杀平台”的独立 AI 编排服务，基于 FastAPI 实现。后端 `triflow-server` 通过内部接口调用本服务，用于创作者 AI 辅助、NPC 对话、会话记忆写入和剧情一致性检查。

## 功能范围

- 创作者 AI 辅助：剧本主档、角色设定、剧情节点、线索和可玩性评估建议。
- NPC 对话：根据玩家行动、当前硬状态、已解锁线索和记忆生成 NPC 回复。
- 记忆写入：保存对局中的角色记忆、线索核验、推进提示等摘要。
- 一致性检查：检查剧情推进、线索和角色设定之间的基本冲突。
- RAG/检索：默认使用本地内存向量存储，支持切换到 Milvus。

## 目录结构

```text
triflow-ai-service/
├─ app/
│  ├─ main.py                  # FastAPI 应用入口
│  ├─ api/                     # 路由、依赖和鉴权
│  │  └─ routes/               # creator_assist / npc / memory / consistency
│  ├─ adapters/                # 大模型适配器，支持 qwen / llama
│  ├─ core/                    # 配置与服务容器
│  ├─ memory/                  # 会话记忆存储
│  ├─ retrieval/               # RAG 检索与向量存储
│  ├─ schemas/                 # 请求/响应模型
│  ├─ services/                # AI 业务服务
│  └─ tools/                   # 创作工具和 NPC 工具编排
├─ scripts/                    # 本地演示、延迟采样和素材生成脚本
├─ tests/                      # 单元测试
├─ .env.example                # 环境变量示例
├─ Dockerfile                  # 容器启动配置
└─ requirements.txt            # Python 依赖
```

## 环境要求

- Python 3.11 推荐。
- Windows 本地演示可使用 Conda、venv 或已有 Python 环境。
- 如果只做本地演示，可以不配置真实大模型 Key；服务会走内置回退逻辑。
- 如果需要真实模型生成效果，需要配置 OpenAI SDK 兼容接口，例如通义千问兼容接口或本地 OpenAI-compatible 服务。

## 本地启动

进入服务目录：

```powershell
cd E:\Users\86186\Desktop\grauduation_code\triflow-main\triflow-ai-service
```

创建并激活虚拟环境，二选一即可。

Conda：

```powershell
conda create -n triflow-ai-service python=3.11 -y
conda activate triflow-ai-service
```

venv：

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
```

安装依赖：

```powershell
python -m pip install -r requirements.txt
```

复制环境变量文件：

```powershell
Copy-Item .env.example .env
```

启动服务：

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

启动成功后访问：

```text
http://127.0.0.1:8001/docs
```

如果 Swagger 文档可以打开，说明 AI 服务已启动。

## Docker 启动

在 `triflow-ai-service` 目录执行：

```powershell
docker build -t triflow-ai-service .
docker run --rm -p 8001:8001 --env-file .env triflow-ai-service
```

容器内默认监听 `0.0.0.0:8001`，宿主机访问：

```text
http://127.0.0.1:8001/docs
```

## 环境变量

主要配置来自 `.env`，可参考 `.env.example`。

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `TRIFLOW_AI_SERVICE_NAME` | `Triflow AI Service` | FastAPI 服务名称 |
| `TRIFLOW_AI_API_PREFIX` | `/internal/ai` | 预留 API 前缀配置 |
| `TRIFLOW_INTERNAL_SERVICE_TOKEN` | `dev-internal-token` | 内部接口鉴权 token |
| `TRIFLOW_DEFAULT_MODEL_PROVIDER` | `qwen` | 默认模型提供方，支持 `qwen` / `llama` |
| `TRIFLOW_OPENAI_BASE_URL` | 空 | OpenAI 兼容接口地址 |
| `TRIFLOW_OPENAI_API_KEY` | 空 | OpenAI 兼容接口 Key |
| `TRIFLOW_QWEN_MODEL` | `qwen-turbo` | qwen 适配器使用的模型名 |
| `TRIFLOW_LLAMA_MODEL` | `llama-3.1-8b-instruct` | llama 适配器使用的模型名 |
| `TRIFLOW_OPENAI_TIMEOUT_SECONDS` | `30` | 模型请求超时时间 |
| `TRIFLOW_OPENAI_TEMPERATURE` | `0.2` | 模型温度参数 |
| `TRIFLOW_MEMORY_RECENT_LIMIT` | `5` | 最近记忆读取条数 |
| `TRIFLOW_VECTOR_STORE_PROVIDER` | `memory` | 向量存储提供方，支持 `memory` / `milvus` |
| `TRIFLOW_MILVUS_URI` | 空 | Milvus 地址 |
| `TRIFLOW_MILVUS_TOKEN` | 空 | Milvus Token |
| `TRIFLOW_MILVUS_DB_NAME` | `default` | Milvus 数据库名 |
| `TRIFLOW_MILVUS_EMBEDDING_MODEL` | `all-MiniLM-L6-v2` | Milvus embedding 模型 |
| `TRIFLOW_MILVUS_TEXT_MAX_LENGTH` | `8192` | 写入向量库的文本最大长度 |

当前 `memory/redis_memory_store.py` 是本地内存占位实现，不依赖外部 Redis 进程。

## 内部接口

所有业务接口都需要请求头：

```text
X-Internal-Service-Token: dev-internal-token
```

接口列表：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/internal/ai/creator-assist` | 创作者 AI 辅助 |
| `POST` | `/internal/ai/npc/respond` | NPC 对话回复 |
| `POST` | `/internal/ai/memory/upsert` | 写入会话记忆 |
| `POST` | `/internal/ai/consistency/check` | 剧情一致性检查 |

示例请求：

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri http://127.0.0.1:8001/internal/ai/consistency/check `
  -Headers @{ "X-Internal-Service-Token" = "dev-internal-token" } `
  -ContentType "application/json" `
  -Body '{"scriptId":"demo","versionId":"v1","checks":["plot"],"context":{"summary":"灯影旧契演示剧本"}}'
```

## 与 Java 后端联调

`triflow-server` 默认调用：

```text
http://127.0.0.1:8001/internal/ai/*
```

本地联调时通常先启动 AI 服务，再启动 Java 后端和 Web 前端。后端配置项位于：

```text
triflow-server/base/src/main/resources/config/local/ai.yml
```

如需修改 AI 服务地址，可设置：

```powershell
$env:TRIFLOW_LARP_AI_BASE_URL="http://127.0.0.1:8001"
```

后端内部调用需要与本服务的 `TRIFLOW_INTERNAL_SERVICE_TOKEN` 保持一致。

## 运行测试

在 `triflow-ai-service` 目录执行：

```powershell
python -m unittest discover -s tests
```

也可以运行单个测试文件：

```powershell
python -m unittest tests.test_ai_service_api
python -m unittest tests.test_creator_tool_orchestrator
python -m unittest tests.test_npc_memory_main_flow
```

## 常见问题

### 访问接口返回 401

检查请求头是否带了：

```text
X-Internal-Service-Token: dev-internal-token
```

如果 `.env` 中修改了 `TRIFLOW_INTERNAL_SERVICE_TOKEN`，请求头也必须同步修改。

### 没有配置模型 Key，服务还能启动吗

可以启动。`TRIFLOW_OPENAI_BASE_URL` 或 `TRIFLOW_OPENAI_API_KEY` 为空时，大模型适配器会走本地回退逻辑，适合答辩演示和离线烟测；但生成质量会弱于真实模型。

### 端口 8001 被占用

换一个端口启动：

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 18001
```

同时需要把 Java 后端的 AI 服务地址改成新端口，例如：

```powershell
$env:TRIFLOW_LARP_AI_BASE_URL="http://127.0.0.1:18001"
```

### Swagger 文档打不开

先确认进程是否启动，并检查终端是否有依赖缺失或端口占用错误。正常启动后应能访问：

```text
http://127.0.0.1:8001/docs
```
