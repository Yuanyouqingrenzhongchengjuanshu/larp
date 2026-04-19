# Windows 原生运行说明

## 依据

以下内容基于本轮在 Windows + PowerShell 环境中的真实观察：

- `http://127.0.0.1:8001/docs` 返回 `200`
- `http://127.0.0.1:7100/doc.html` 返回 `200`
- `http://127.0.0.1:7200` 返回 `200`
- `8001` 对应进程命令行为：

```text
"E:\Developer\miniconda3\envs\triflow-ai-service\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

- `7100` 对应进程为 `com.glowxq.triflow.base.BaseApplication`
- `7200` 对应进程为 Vite 开发服务
- 本机 MySQL 可使用 `root / 1234` 访问，`murder_mystery_game2` 数据库存在
- 本机 Redis `6379` 返回 `PONG`

说明：

- 这些事实只能证明“当前机器上已有一条可访问的原生运行链路”
- 不等于这些服务都是本轮由脚本新启动的

## 适用场景

适用于以下情况：

- Docker Desktop 未启动或被系统服务阻塞
- 希望直接用本机 MySQL、Redis、Python、Node、Maven 联调
- 需要答辩前快速演示创作者、玩家、管理端主链路

## 当前原生链路

当前机器上已经观察到的原生链路如下：

- AI Service：`127.0.0.1:8001`
- Spring Boot Server：`127.0.0.1:7100`
- Web Admin：`127.0.0.1:7200`

配套本地依赖：

- MySQL：`localhost:3306`
- Redis：`localhost:6379`

## 推荐启动命令

### 1. 启动 AI Service

在 [triflow-ai-service](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-ai-service) 目录执行：

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8001
```

如果你使用 Conda，可以先切换到已有环境，再执行上面的命令。

### 2. 启动 Spring Boot

在 [triflow-server](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-server) 目录执行：

```powershell
mvn -pl base spring-boot:run
```

当前本地配置默认读取：

- MySQL：`localhost:3306`
- 数据库：`murder_mystery_game2`
- 用户：`root`
- 密码：`1234`
- Redis：`localhost:6379`
- AI Service：`http://127.0.0.1:8001`

### 3. 启动 Web Admin

在 [triflow-web](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-web) 目录执行：

```powershell
pnpm dev:admin
```

默认开发端口为 `7200`。

## 启动后检查

建议按以下顺序检查：

1. AI Service 文档页：

```powershell
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:8001/docs
```

2. Spring Boot 文档页：

```powershell
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:7100/doc.html
```

3. Web 首页：

```powershell
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:7200
```

如果都返回 `200`，说明原生联调链路至少在入口层是通的。

## 当前边界

本轮已经有证据支持：

- Windows 下可走原生启动链路
- AI / Server / Web 三个入口当前机器上均可访问
- 本机 MySQL / Redis 与本地配置相匹配

本轮仍未完成的验证：

- 原生链路下的完整业务端到端操作录屏
- 玩家会话全链路人工点击验证
- Web -> Server -> AI Service 一次真实剧情动作回放
- Docker 与原生两套启动方式的统一文档收口

以上仍应标记为“待确认”。
