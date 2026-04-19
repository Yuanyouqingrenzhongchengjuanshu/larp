# 仓库扫描：沉浸式国风剧本杀平台（Think）

## 1. 扫描范围

- 当前阶段：`Think`
- 必须依据：
  - `开题报告 - 副本.docx`
  - 当前项目仓库目录
- 可选参考：
  - `docs/larp/requirements_from_proposal.md`
- 本轮边界：
  - 只扫描前端、后端、AI 服务、部署目录
  - 只标注可复用模块与缺失模块
  - 不新增业务代码
  - 不补设计方案

## 2. 开题报告确认的目标基线

根据 `开题报告 - 副本.docx`，本项目主题和主链路可以确认如下：

- 项目名称：沉浸式国风剧本杀平台
- 核心对象：剧本创作者、玩家、AI 虚拟角色
- 核心功能：
  - 剧本可视化创作
  - 国风 AI 角色互动
  - 智能组队匹配
  - 动态剧情推演
  - 虚拟场景构建
- 关键问题：
  - 控制国风语义错误与 AI 幻觉
  - 保证多人互动时的实时响应
  - 平衡匹配质量与等待时间
  - 维护长剧本下的剧情一致性
- 技术约束：
  - 后端：Java + Spring Boot 3
  - AI 服务：Python 3.9+ + FastAPI
  - 前端：Vue 3 + Three.js
  - 数据层：MySQL 8.0 + Redis + Milvus
  - AI 能力：Qwen / Llama，结合 LangChain 或同类记忆增强方案
  - 部署：Docker + Kubernetes

## 3. 当前仓库结构基线

### 3.1 根目录观察

| 目录/文件 | 观察 | 对 MVP 的意义 |
| --- | --- | --- |
| `triflow-server` | Java 多模块后端工程，包含 `base`、`common`、`business`、`sql`、`docs` | 可复用为后端基础底座 |
| `triflow-web` | Vue 3 Monorepo，包含 `apps/web-admin`、`apps/backend-mock` 和多个基础包 | 可复用为后台管理端/创作者后台底座 |
| `triflow-app` | UniApp 移动端工程，已有 `pages`、`api`、`components`、`store` | 可复用为移动端玩家入口底座 |
| `docker`、`docker-compose.yml`、`deploy*.sh` | 已有容器化与一体化部署脚本 | 可复用为本地联调和 MVP 部署基础 |
| `scripts` | 启停与 SQL 清理脚本 | 可复用为开发运维辅助 |
| `docs/larp` | 本轮前已有 `requirements_from_proposal.md` | 适合作为剧本杀专项文档目录 |

### 3.2 总体判断

当前仓库更接近一个三端通用脚手架，而不是已经完成领域建模的“剧本杀业务仓库”。

- 已有较完整的账号、内容、文件、AI 配置与部署底座
- 未见围绕“剧本、房间、匹配、剧情状态、场景渲染”的领域模块
- `triflow-server/business` 当前仅看到 `pom.xml`，尚未承载明确业务域代码

## 4. 可复用基础能力

### 4.1 后端可复用能力

| 能力 | 依据目录/文件 | 可复用判断 |
| --- | --- | --- |
| 认证鉴权与用户体系 | `triflow-server/base/.../auth`、`system`、`AuthController.java`、`SysUserController.java`、`SysRoleController.java`、`SysMenuController.java` | 可直接复用，适合作为创作者/玩家/运营账号与权限基础 |
| 通用 AI 能力底座 | `triflow-server/common/common-ai`、`triflow-server/base/.../ai`、`AiController.java`、`SysAiConfigController.java`、`AiCallLogController.java` | 可复用，但当前更像“通用聊天/模型配置/调用日志”底座，不是剧本杀专用 AI 能力 |
| 对话记忆 | `triflow-server/common/common-ai/.../ChatMemoryAutoConfiguration.java`、`RedisChatMemoryRepository.java` | 可复用为会话记忆基础，但尚不足以支撑长剧本剧情状态树 |
| Redis 缓存与消息 | `triflow-server/common/common-db-redis` | 可复用为缓存、会话、轻量实时协同基础 |
| MySQL ORM 与迁移 | `triflow-server/common/common-db-mysql`、Flyway 相关配置、`triflow-server/sql/init.sql` | 可复用为核心关系数据存储基础 |
| CMS 文本内容管理 | `triflow-server/base/.../cms`、`CmsTextController.java`、`CmsTextCategoryController.java` | 可部分复用为公告、帮助、活动说明、剧本简介等内容管理 |
| 文件上传与对象存储 | `triflow-server/base/.../file`、`triflow-server/common/common-oss` | 可复用为剧本封面、角色立绘、场景素材等资源存储基础 |
| 通知能力 | `triflow-server/base/.../notify` | 可复用为报名通知、组队通知、系统消息等基础能力 |
| 钱包/支付相关模块 | `triflow-server/base/.../wallet`、`wechat` | 可复用价值存在，但是否进入 MVP 待确认 |

### 4.2 Web 端可复用能力

| 能力 | 依据目录/文件 | 可复用判断 |
| --- | --- | --- |
| 管理后台骨架 | `triflow-web/apps/web-admin` | 可直接复用为创作者后台、运营后台、内容审核后台基础壳 |
| AI 配置/提示词/调用日志页面 | `triflow-web/apps/web-admin/src/views/ai/config`、`prompt`、`call-log` | 可复用为模型配置与 Prompt 管理后台 |
| CMS、文件、系统管理页面 | `triflow-web/apps/web-admin/src/views/cms`、`file`、`system` | 可复用为内容管理、素材管理、用户和权限管理 |
| 通用前端基础包 | `triflow-web/packages/*` | 可复用为请求封装、状态管理、样式和类型基础 |
| 后端 Mock | `triflow-web/apps/backend-mock` | 可复用为前端原型联调，但不构成正式业务能力 |

### 4.3 App 端可复用能力

| 能力 | 依据目录/文件 | 可复用判断 |
| --- | --- | --- |
| 登录、个人中心、通知、钱包等基础页面 | `triflow-app/src/pages/login`、`me`、`notification`、`wallet`、`profile` | 可复用为玩家端账户与基础设置能力 |
| 通用 AI 对话组件 | `triflow-app/src/components/ai-chat/ai-chat.vue`、`triflow-app/src/api/ai.ts` | 可复用为 AI 交互原型基础，但当前是通用聊天，不含角色设定、剧情上下文和多人同步 |
| API/状态/请求基础设施 | `triflow-app/src/api`、`src/http`、`src/store` | 可复用为玩家端后续业务页面的调用基础 |

### 4.4 部署侧可复用能力

| 能力 | 依据目录/文件 | 可复用判断 |
| --- | --- | --- |
| Docker Compose 本地联调 | `docker-compose.yml` | 可直接复用 |
| 一体化容器部署 | `docker/all-in-one`、`deploy-all-in-one.sh` | 可复用为单机演示环境 |
| MySQL/Redis/MinIO 服务编排 | `docker-compose.yml`、`docker/mysql`、`docker/nginx` | 可直接复用 |

## 5. 缺失模块与仓库空白

以下判断只基于本轮已读取目录和检索结果。

### 5.1 后端与 AI 服务缺失

| 缺失项 | 当前仓库现状 | 判断 |
| --- | --- | --- |
| 独立 Python AI 服务 | 未发现独立 `FastAPI`/Python 服务目录；仓库内仅看到 `scripts/cleanup_sql.py` 这类辅助脚本 | 明显缺失 |
| Milvus / 向量数据库接入 | 未发现 `milvus`、`pymilvus` 相关目录或代码 | 明显缺失 |
| LangChain 或同类检索/记忆编排 | 未发现 `langchain` 相关代码 | 明显缺失 |
| 国风知识库 / RAG 约束 | 未发现知识库、知识图谱、RAG 检索链路相关模块 | 明显缺失 |
| 剧情状态树 / 全局状态机 | 未发现剧本状态、分支状态、线索追踪相关模块 | 明显缺失 |
| 智能匹配与房间会话 | 未发现玩家画像、匹配池、房间、座位、开局状态相关模块 | 明显缺失 |
| 剧本领域模型 | 未发现剧本、章节、角色卡、线索、分支节点等实体/接口 | 明显缺失 |

### 5.2 前端缺失

| 缺失项 | 当前仓库现状 | 判断 |
| --- | --- | --- |
| 剧本可视化创作界面 | 未发现剧本编辑器、剧情流程图、节点编排界面 | 明显缺失 |
| 玩家组队匹配页面 | 未发现匹配大厅、房间、准备页、组队过程页面 | 明显缺失 |
| 动态剧情游玩页面 | 未发现角色扮演、线索推进、剧情状态展示页面 | 明显缺失 |
| 虚拟场景渲染 | 原扫描未检索到；后续已在 `web-admin` 玩家会话页补充 `Three.js` 基础轻场景 | 基础能力已补，完整沉浸空间仍待扩展 |
| 多人实时互动前端链路 | 未发现房间同步、实时消息、语音互动相关页面/模块 | 明显缺失 |

### 5.3 部署缺失

| 缺失项 | 当前仓库现状 | 判断 |
| --- | --- | --- |
| Kubernetes 资源清单 | 未发现 `k8s`、`helm`、`kubectl`、`Deployment` 相关资源文件 | 明显缺失 |
| AI 服务容器编排 | `docker-compose.yml` 当前只明确覆盖 MySQL、Redis、MinIO、Server、Web/Nginx | 明显缺失 |
| Milvus 容器编排 | 未发现 Milvus 服务定义 | 明显缺失 |

## 6. 当前代码基线结论

### 6.1 已能说明的代码基线

- 当前仓库基线是一个可运行的三端通用开发底座，不是剧本杀业务的现成实现
- 后端已经具备用户、权限、内容、文件、通知、钱包、微信、通用 AI 配置与聊天底座
- Web 端已经具备成熟后台壳，适合作为创作者后台/运营后台起点
- App 端已经具备账户与基础页面能力，并有一个通用 AI 聊天组件
- 部署侧已经具备 MySQL、Redis、MinIO、后端、Web 的 Docker 化基础

### 6.2 与开题报告相比的缺口

当前仓库尚未进入剧本杀主链路实现阶段，至少还缺：

- 剧本创作域模型与可视化编辑
- 国风角色设定、知识约束和剧情记忆
- 玩家组队匹配与房间状态
- 动态剧情引擎与状态持久化
- 虚拟场景构建与 Three.js 渲染
- 独立 FastAPI AI 服务
- Milvus 向量检索链路
- Kubernetes 部署资源

## 7. 后续模块应加在哪里

以下内容属于基于当前仓库结构的落点判断，不是既成事实。

### 7.1 后端模块放置判断

| 目标模块 | 建议位置 | 判断依据 |
| --- | --- | --- |
| 剧本、角色、章节、线索、分支、房间、匹配等剧本杀领域模块 | 优先放入 `triflow-server/business` 下新增业务模块 | `business` 目录已预留但当前为空，符合“通用能力在 common/base，领域能力进 business”的结构意图 |
| 通用 AI 适配、缓存、日志、OSS、数据库基础能力 | 延续放在 `triflow-server/common` | 当前通用底座已集中在 `common` |
| 若必须快速复用现有控制器模式 | 可在 `triflow-server/base` 继续扩展，但是否继续把业务代码放在 `base` 待确认 | 当前多数现有控制器在 `base`，但从目录语义看不应无限堆叠 |

### 7.2 AI 服务放置判断

| 目标模块 | 建议位置 | 判断依据 |
| --- | --- | --- |
| FastAPI AI 服务 | 建议新增根目录级独立服务目录，目录名如 `triflow-ai` 或 `triflow-ai-service`，具体命名待确认 | 当前根目录已按 `triflow-server`、`triflow-web`、`triflow-app` 分服务组织；Python AI 服务尚不存在 |
| Milvus、RAG、知识库、角色记忆、剧情记忆 | 建议与 FastAPI AI 服务同层建设 | 这些能力更贴近 AI 编排层，不适合直接塞进现有前端目录 |

### 7.3 前端模块放置判断

| 目标模块 | 建议位置 | 判断依据 |
| --- | --- | --- |
| 创作者后台、运营后台、剧本管理后台 | `triflow-web/apps/web-admin/src/views` 下新增剧本杀业务域页面 | 当前 `web-admin` 已具备后台骨架和 AI/CMS/系统管理能力 |
| 玩家移动端页面 | `triflow-app/src/pages`、`src/api`、`src/components` | 当前 App 已有完整页面与 API 组织方式 |
| 沉浸式 3D 场景前端 | 当前先在 `web-admin` 玩家会话页落地 Three.js 基础轻场景；独立玩家前台应用可作为后续增强 | 开题报告明确前端含 `Vue 3 + Three.js`，当前实现满足基础取证，不等同于完整沉浸式前台 |

### 7.4 部署模块放置判断

| 目标模块 | 建议位置 | 判断依据 |
| --- | --- | --- |
| FastAPI 服务、Milvus 等本地联调编排 | 扩展 `docker-compose.yml` 与 `docker/` 子目录 | 当前 Docker 联调入口已在此处 |
| Kubernetes 部署清单 | 建议新增根目录级 `k8s/` 或等价部署目录，具体命名待确认 | 当前仓库未见 K8s 资源目录 |

## 8. 本轮结论

- 当前代码基线已经足够支撑 MVP 的“基础设施层”，尤其是账号、权限、内容、文件、AI 通用能力和 Docker 部署
- 当前代码基线尚不足以支撑“沉浸式国风剧本杀平台”的主链路业务
- 后续新增模块的主要落点已经可以判断：
  - 剧本杀业务后端优先进入 `triflow-server/business`
  - 独立 AI 服务需要新增根目录级 Python 服务目录
  - 创作者后台优先复用 `triflow-web/apps/web-admin`
  - 玩家移动端优先复用 `triflow-app`
  - 3D 场景前端大概率需要在 `triflow-web/apps` 下新增独立前台应用，具体命名与承载端待确认
