# Windows 本地运行说明

## 依据

- 本轮实机环境：Windows，PowerShell
- 已验证可执行：
  - `docker --version`
  - `docker compose version`
  - Web `vitest`
  - AI Python `unittest`
  - Java `mvn test`
- 本轮已观察到的系统阻塞：
  - `docker info` 失败，错误指向 `//./pipe/dockerDesktopLinuxEngine`
  - `com.docker.service` 状态为 `Stopped`
  - 宿主机已有端口占用：`3306`、`6379`、`8001`

以上都是真实观察结果，不代表项目容器本身已经启动完成。

## 本轮新增支持

- 新增根目录 PowerShell 启动脚本 [deploy.ps1](/E:/Users/86186/Desktop/grauduation_code/triflow-main/deploy.ps1)
- 脚本能力：
  - 检查 Docker CLI 和 Docker 引擎状态
  - 尝试启动 Docker Desktop
  - 自动创建 `.env`
  - 检测 Windows 常见端口冲突
  - 在默认端口被占用时改写为安全端口
  - 执行 `docker compose up -d --build`
  - 等待 MySQL、Redis、MinIO、AI Service、Server、Web 就绪

## 推荐启动方式

### 1. 先启动 Docker Desktop

如果你已经手动打开 Docker Desktop，可以跳过这一步。

如果命令行里执行 `docker info` 仍然失败，优先检查：

- Docker Desktop 是否已经完全启动
- 当前是否启用了 Linux engine
- WSL / Docker Desktop service 是否正常

### 2. 在项目根目录执行

```powershell
.\deploy.ps1 start
```

如果你怀疑本机端口冲突较多，直接用安全端口模式：

```powershell
.\deploy.ps1 start -UseSafePorts
```

### 3. 查看运行状态

```powershell
.\deploy.ps1 status
```

### 4. 查看日志

查看全部日志：

```powershell
.\deploy.ps1 logs
```

查看单个服务日志：

```powershell
.\deploy.ps1 logs -Service server
.\deploy.ps1 logs -Service ai-service
```

### 5. 停止服务

```powershell
.\deploy.ps1 stop
```

## 端口策略

默认 Compose 端口仍保持原配置，但 `deploy.ps1` 会在发现冲突时自动改写 `.env` 中的宿主机端口。

当前脚本内置的安全端口候选如下：

- MySQL：`13306`
- Redis：`16379`
- Server：`17100`
- Web：`17200`
- AI Service：`18001`
- MinIO API：`19000`
- MinIO Console：`19001`

说明：

- 这些只影响宿主机访问端口
- 容器内部依赖仍使用 `mysql:3306`、`redis:6379`、`ai-service:8001`
- 因此不会影响 Spring Boot 与 AI Service 的容器内互联

## 常见问题

### `docker info` 提示找不到 `dockerDesktopLinuxEngine`

这说明 Docker CLI 在，但 Linux engine 还没起来。优先排查：

- 先手动打开 Docker Desktop，等状态变成 Running
- 确认 Docker Desktop 当前使用的是 Linux containers
- 如果 `com.docker.service` 没启动，可能需要管理员权限处理

### `3306`、`6379`、`8001` 已被占用

这属于宿主机冲突，不是项目内部冲突。直接执行：

```powershell
.\deploy.ps1 start -UseSafePorts
```

脚本会把 `.env` 中的宿主机映射改成可用端口。

### 已有 `.env`

如果根目录已经有 `.env`，脚本会复用它，不会重置其他配置。只有在：

- 你显式传入 `-UseSafePorts`
- 或默认端口已被占用且当前 `.env` 仍使用默认端口

脚本才会改写对应端口值。

## 当前验证边界

本轮已经完成：

- PowerShell 启动脚本落地
- Windows 本地启动步骤文档化
- 端口冲突处理策略落地

本轮尚未完成的真实验证：

- `docker compose up -d --build` 在当前机器上的完整成功启动
- 容器健康检查全部通过
- Web -> Server -> AI Service 的端到端联调

以上项目当前仍应标记为“待确认”。
