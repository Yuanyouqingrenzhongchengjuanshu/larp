# 夜巡血簿玩家线交接说明（2026-04-16）

## 1. 本次交接结论

- 已通过前端创作者页面真实创建完整样例剧本 `夜巡血簿`
- 已通过前端发布页提交发布申请
- 已通过治理端审核页执行 `APPROVE`
- 当前数据库中该剧本已为 `RELEASED`
- 玩家大厅已能看到该剧本标题

当前交接目标不是继续补创作页，而是把这份样例剧本交给玩家游戏线做真实玩家流程测试和运行时修正。

## 2. 实际落库结果

### 2.1 剧本主档

| 字段 | 值 |
| --- | --- |
| `scriptId` | `13` |
| `versionId` | `14` |
| `title` | `夜巡血簿` |
| `publishStatus` | `RELEASED` |
| `creatorId` | `3` (`jack`) |
| `playerCountMin` | `4` |
| `playerCountMax` | `4` |
| `expectedDurationMinutes` | `90` |

### 2.2 内容规模

| 项目 | 数量 |
| --- | --- |
| 玩家角色 | `4` |
| AI NPC | `3` |
| 剧情节点 | `4` |
| 分支 | `4` |
| 线索 | `5` |

## 3. 已创作完成的样例内容

### 3.1 玩家角色

- 裴砚书
- 沈观澜
- 谢清词
- 陆沉舟

### 3.2 AI NPC

- 更夫
- 掌灯侍女
- 账房老仆

### 3.3 剧情节点

| 节点 | 类型 | 摘要 |
| --- | --- | --- |
| `node-1` | `OPENING` | 四名协查者在更房会合，更夫交出错置的夜巡木牌，账房血迹与异常交接浮出水面 |
| `node-2` | `INVESTIGATION` | 核对值夜册残页、封签账册与出入登记，NPC 证词开始冲突 |
| `node-3` | `CONFRONTATION` | 祠堂对质，公开木牌、残页和登记改动，逼谢清词回应灭证动机 |
| `node-4` | `ENDING` | 根据证据链和最终指认进入收束，输出阵营与角色结果 |

### 3.4 分支

| 分支 | 触发规则 |
| --- | --- |
| `node-1 -> node-2` | 公开夜巡木牌并核对值夜册后，正式进入调查追问 |
| `node-2 -> node-3` | 账册残页、封签痕迹与登记冲突形成闭环后，进入祠堂对质 |
| `node-3 -> node-4` | 完成终局指认并公开站队后，进入结算收束 |
| `node-2 -> node-4` | 若调查轮次耗尽且关键线索未闭环，则强制进入证据不足收束 |

### 3.5 线索

- 夜巡木牌
- 值夜册残页
- 重贴封签账册
- 涂改出入登记
- 更房口供冲突

## 4. 当前已经真实接到玩家运行时的内容

以下部分当前是已经真实接到玩家运行时的，不是停留在创作者页面：

1. 玩家大厅按 `script.publish_status = RELEASED` 读取数据库剧本主档
2. 玩家详情页读取数据库剧本主档
3. 匹配创建时会读取数据库中的剧本主档人数和版本绑定
4. 房间运行时会从数据库读取 `script_role` 作为玩家角色 / AI NPC 角色包
5. 结算逻辑已经不再只认硬编码 `SUCCESS_SCRIPT_ID = 1001`
6. 对于拥有以下四个玩家角色名的剧本：
   - 裴砚书
   - 沈观澜
   - 谢清词
   - 陆沉舟
   当前会进入 `夜巡血簿` 专用结算口径

这意味着：

- 这份样例剧本已经不是“只在数据库里躺着的内容”
- 至少剧本主档、角色包、发布状态、结算识别链已经进入玩家主链路

## 5. 当前还没有真实接入玩家运行时的内容

以下内容虽然已经在创作者页面和数据库里存在，但玩家房间运行时目前还没有完全按这份剧本版本内容消费：

1. `plot_node`
   - 玩家运行时当前没有按数据库剧情节点来驱动房间阶段
   - 运行时仍使用 `LarpPlayerServiceImpl` 中的固定阶段骨架：
     - `stage-opening`
     - `stage-investigation`
     - `stage-confrontation`

2. `plot_clue`
   - 开局线索和局内可见线索当前仍是运行时构造：
     - 例如 `夜巡木牌`
     - `ledger-corner / 沾血账角`
   - 不是直接从 `plot_clue` 全量注入

3. `plot_branch`
   - 当前分支规则已在创作者版本中落库
   - 但玩家运行时还没有按这些分支规则做真实状态流转

4. 完整终局判定
   - 当前 `真相成立 / 对质待完成` 这类结算语义主要还是运行时规则和角色名识别
   - 还不是由创作者版本里的剧情节点、线索闭环和分支规则共同驱动

## 6. 给玩家线会话的直接结论

这份样例剧本已经足够作为玩家线的主测试样例，但要明确：

- 它现在是：
  - `真实创建`
  - `真实发布`
  - `真实审核`
  - `真实进入大厅`
  - `真实进入角色包和结算识别`

- 它现在还不是：
  - “剧情节点、线索包、分支规则 100% 由创作者版本驱动的完整运行时”

所以玩家线的工作重点，不是再造一个剧本，而是把这份 `夜巡血簿` 的版本内容真正灌进房间运行时。

## 7. 玩家线优先测试项

### 当前玩家线测试入口

- 推荐主测试剧本：`夜巡血簿`
- `scriptId = 13`
- `versionId = 14`
- 最低玩家数：`4`
- 当前已验证可见 NPC：
  - 更夫
  - 掌灯侍女
  - 账房老仆
- 当前已接入运行时的核心内容：
  - 已发布剧本主档
  - 角色包
  - 开局与会话页
  - 专用结算口径
- 当前仍需保持 `待确认` 的内容：
  - 创作者版本 `plot_node / plot_clue / plot_branch` 是否 100% 驱动运行时
  - 证据不足收束分支是否已完全按版本规则触发

完整流程检测稿见：

- [night_watch_full_playtest_flow.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/night_watch_full_playtest_flow.md)

建议下一会话优先按这个顺序测：

1. 玩家大厅是否能稳定看到 `夜巡血簿`
2. 玩家详情页是否展示正确：
   - 标题
   - 人数 `4/4`
   - 时长 `90`
3. 四人匹配是否能成局
4. 开局后分配的玩家角色是否来自：
   - 裴砚书
   - 沈观澜
   - 谢清词
   - 陆沉舟
5. AI NPC 是否来自：
   - 更夫
   - 掌灯侍女
   - 账房老仆
6. 进入对质后，结算页是否仍能给出：
   - `campResult`
   - `roleOutcome`
   - `playerFeedback`

## 8. 玩家线建议优先修改项

### P0

1. 把 `plot_clue` 注入房间运行时
   - 不再只靠固定的 `夜巡木牌 / 沾血账角`

2. 把 `plot_node` 注入运行时阶段推进
   - 不再只靠硬编码阶段名

3. 把 `plot_branch` 注入终局推进条件
   - 至少让 `node-2 -> node-3` 和 `node-2 -> node-4` 两条路径可被运行时识别

### P1

4. 用创作者版本里的线索闭环来驱动结算，而不是只靠角色名识别

5. 让玩家反馈真正落库，而不是只停留在前端本地出口

## 9. 相关文件与定位

### 当前样例内容文档

- [demo_script_night_watch_package.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/demo_script_night_watch_package.md)
- [night_watch_full_playtest_flow.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/night_watch_full_playtest_flow.md)
- [playable_script_acceptance.md](/E:/Users/86186/Desktop/grauduation_code/triflow-main/docs/larp/playable_script_acceptance.md)

### 当前运行时关键代码

- [LarpPlayerServiceImpl.java](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java)
- [LarpPlayerServicePersistenceTest.java](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpPlayerServicePersistenceTest.java)

### 本次真实创作脚本

- [create-night-watch-sample.mjs](/E:/Users/86186/Desktop/grauduation_code/triflow-main/triflow-web/scripts/create-night-watch-sample.mjs)

## 10. 交接结论

玩家线不需要再从零造样例剧本。

现在应直接以：

- `scriptId = 13`
- `versionId = 14`
- `title = 夜巡血簿`

作为主测试对象，继续补房间运行时对创作者版本内容的真实消费链路。
