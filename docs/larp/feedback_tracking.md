# LARP 反馈追踪表

说明：
- 本表只记录当前会话中已经明确确认的反馈与验证状态。
- 状态统一分为 `已验证`、`代码已接入未实测`、`待确认`、`待处理`。
- 其中 `已验证` 表示已有真实运行或测试结果支撑；`代码已接入未实测` 表示代码里已经能看到对应功能，但还缺浏览器或真实联调验证；`待确认` 表示原始反馈内容暂时不完整。

| 编号 | 反馈 | 状态 | 证据 | 依赖/风险 | 优先级 | 下一步 |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 原文待确认 | 待确认 | 当前对话里没有保留完整原始表述，无法可靠还原 | 风险是补错方向，误判为 UI、AI 或会话链路问题 | P2 | 先补录原始反馈原文，再判断归属模块 |
| 2 | 返回大厅后快速跳转到未结束游戏的功能不见了 | 已验证 | `LarpPlayerServiceImpl.java`、`RedisLarpRuntimeStateStore.java`、`LarpPlayerServiceMainFlowTest.java`；真实验证过 `GET /larp/player/active-session`、大厅“继续游戏”入口与 Redis `larp:runtime:*` 键 | 依赖房间运行态与会话恢复链路；风险是多账号场景恢复入口不一致 | P0 | 继续做多人场景复测，确认不同账号返回大厅后的恢复入口一致可用 |
| 3 | 原文待确认 | 待确认 | 当前对话里没有保留完整原始表述，无法可靠还原 | 风险是补错方向，误判为公共时间线、AI 回复或 UI 问题 | P2 | 先补录原始反馈原文，再判断应该改前端还是后端 |
| 4 | NPC 说明位置与展示体验 | 代码已接入未实测 | `session/index.vue` 已有说明区块；`larp-player-flow.test.ts` 覆盖了部分展示逻辑 | 依赖会话页布局与右侧信息区渲染；风险是说明过长影响首屏输入区 | P1 | 浏览器里复测说明区块是否易发现、是否需要收起/展开优化 |
| 5 | 动作类型先选再发消息 | 代码已接入未实测 | `session/index.vue` 中已有结构化动作入口；后端会话提交链路已通过 `LarpPlayerServiceMainFlowTest` | 依赖会话表单交互与后端提交校验；风险是前后端动作语义不一致 | P1 | 在真实局内连续选择不同动作类型，确认提交后语义、日志和 NPC 回复一致 |
| 6 | 收到新消息后是否自动朗读 | 已验证 | 2026-04-19 执行 `python tmp\verify_lamp_contract_tts_browser.py` 通过；最新复跑在 `sessionId=8007` 注入可观测 Web Speech API，覆盖 `朗读全部`、本人提交后 NPC 回复朗读、`mask` 新消息进入 `jack` 页面后的自动播报，写入 `output/browser-lamp-contract-tts/tts-browser-verification-summary.json`，`speakCallCount=3`，`consoleErrors=[]` | 已验证页面调用浏览器 Web Speech API；仍不等同于人工听音确认系统扬声器输出 | P2 | 答辩录屏前做一次人工听音，确认浏览器/系统音量和输出设备正常 |
| 7 | 刚进房间时需要背景介绍且可收放 | 代码已接入未实测 | `session/index.vue` 已接入背景提要/阶段引导；`larp-player-flow.test.ts` 覆盖了部分布局与折叠行为 | 依赖会话页首屏布局与阶段上下文加载；风险是背景信息挤压输入区 | P1 | 进入房间后确认背景介绍是否首屏可见、收起后是否不挤压输入区 |
| 8 | 原文待确认 | 待确认 | 当前对话里没有保留完整原始表述，无法可靠还原 | 风险是误判为匹配链路、公共时间线或 AI 编排问题 | P2 | 先补录原始反馈原文，再判断是否需要前后端或 AI 修改 |
| 9 | 原文待确认 | 待确认 | 当前对话里没有保留完整原始表述，无法可靠还原 | 风险是误判为匹配链路、公共时间线或 AI 回复问题 | P2 | 先补录原始反馈原文，再判断是否需要前后端或 AI 修改 |
| 10 | AI NPC 回复僵硬、重复、硬塞“下一步”、不回应玩家真实问题 | 已验证 | 已新增并通过 AI service 单测、后端 AI 转发单测；真实 HTTP 烟测确认“其他人呢”“我说的话有声音吗”“你在教我做事”“更夫，我说的话有声音吗？”“更夫，你在教我做事？”等输入不再复读模板、不再把“下一步”塞入 `replyText`、不再以 NPC 名称前缀开头；本轮后端重启后，`node triflow-web/scripts/run-lamp-contract-player-smoke.mjs` 已确认剧本内 NPC 能产生真实回复并写入时间线；2026-04-19 `python tmp\verify_lamp_contract_player_browser_actions.py` 通过，最新复跑中三名玩家从浏览器重新提交动作并写入 `sessionId=8007`；`python tmp\verify_lamp_contract_tts_browser.py` 验证局内回复触发朗读 API | 依赖 AI service fallback、后端转发和玩家房间时间线展示；TTS 已验证 API 调用，人工听音仍需录屏前确认 | P0 | 补一段答辩录屏，覆盖玩家发言、NPC 回复、时间线展示和系统实际发声 |
| 11 | 合适时机由合适 NPC 回复，避免未指定目标时总落到首个 NPC | 已验证 | 并行 agent 与主线程排查确认旧逻辑会在 `resolveTargetNpc()` 末尾固定回退首个 NPC，导致普通发言也被 `shouldTriggerNpcReply()` 短路触发；已拆分显式目标解析、NPC 画像关键词相关性打分和低置信度门控；组合命令 `mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServiceMainFlowTest,LarpInternalAiServiceImplTest" test` 已通过 `31/31`；后端新 jar 重启后，三人 smoke 已确认 `小掌柜周循` 处理账册/旧契调查，`更夫阿戚` 处理三更灯牌追问 | 当前是单 NPC 智能选角和门控，不做多 NPC 同时回复；风险是真实浏览器里还需核对未指定目标的普通闲聊是否保持低打扰 | P0 | 在浏览器房间复测三类输入：普通闲聊不硬回、点名 NPC 准确回、账册/三更类调查由合适 NPC 回 |
| 12 | 点名其他 NPC 后能回复，但回复僵硬、复述玩家原话、缺少角色口供感 | 已验证 | 截图确认 `账房老仆`、`掌灯侍女` 已能被点名回复但原回复会复述玩家原话；已新增并通过 AI service 单测；运行中的 `127.0.0.1:8001` HTTP 烟测确认 `账房老仆 你来说两句`、`掌灯侍女,你还有什么要说的?`、`账房老仆，你知道谁动过钥匙吗？`、非硬编码 `香案童子` 均返回 `ANSWER_ROLE_PROMPT`，且不复读原句、不硬塞“下一步”、不以 NPC 名称前缀开头；本轮 smoke 已确认《灯影旧契》内 `更夫阿戚/小掌柜周循` 不再回退默认 NPC；2026-04-19 浏览器动作验证和 TTS API 验证均在《灯影旧契》局内通过 | 依赖 AI service fallback、后端角色资料透传和玩家房间时间线展示；真实模型输出质量仍需通过更多自由输入样本观察 | P0 | 录制点名 `更夫阿戚`、点名 `小掌柜周循` 和未点名普通发言三类样例 |
| 13 | 剧本聊天窗口似乎有内容限制，多发几条后早先聊天记录像消失 | 已验证 | 并行 agent 与主线程排查确认后端 `pageTimeline` 默认返回最新 10 条窗口，前端原先每秒轮询直接覆盖 `timeline`；已用 TDD 复现旧消息被刷新顶掉的问题，再新增合并去重与“加载更早记录”按钮；`pnpm test:unit apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts` 已通过 `12/12` | 依赖后端最新窗口分页语义；当前修复解决当前页面保留与手动加载旧页，未来 websocket 改造仍必须覆盖“初始历史 + 增量消息 + 断线重连恢复”，否则会再次出现历史缺口 | P1 | 在真实房间连续发送超过 10 条，验证旧记录仍保留、按钮可加载第 2 页；websocket 方案设计时把历史补齐列为硬约束 |
| 14 | 新手创作者完成剧本后，需要在提交前做 AI 可玩性评估，并允许评估后调整或直接提交 | 已验证 | 已新增 `PLAYABILITY_EVALUATION` 项目内工具，发布页新增 `先做 AI 评估` 入口；TDD 覆盖 AI 评估、发布页评估、上下文加载失败禁止评估；`python -m unittest tests.test_ai_service_api tests.test_creator_tool_orchestrator` 已通过 `21/21`；`pnpm test:unit apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts` 已通过 `30/30`；真实 HTTP 正例 `灯影旧契` 返回 `95/READY/LOW`，反例 `缺席旧契` 返回 `70/BLOCKED/HIGH`；2026-04-19 在 `8001` 恢复监听后重跑 `python tmp\verify_lamp_contract_creator_browser.py` 通过，发布页浏览器截图为 `output/browser-lamp-contract-creator/release-evaluation.png`，summary 命中 `READY`、`主档边界`、`玩家角色`、`AI NPC 职责` | 依赖创作者工作台保存出的 workspace 字段完整性，也依赖本地 AI service 与模型服务可用性；演示前需要先确认 `8001` 仍在监听 | P0 | 答辩前先检查 `8001/7100/7200`，再重跑创作者端浏览器脚本固化截图 |
| 15 | 至少准备一个三人完整可玩剧本，支撑从创作者到玩家的答辩演示闭环 | 已验证 | 已新增 `docs/larp/demo_script_three_player_lamp_contract.md` 和 `docs/larp/demo_runs/2026-04-17-creator-to-player-demo.md`；`node triflow-web/scripts/create-lamp-contract-sample.mjs` 已创建/复用《灯影旧契》，`scriptId=14`、`versionId=15`，AI 评估 `95/READY`，管理员审核 `RELEASED`，大厅可见；`chen/root` 已通过 SQL patch 创建为普通玩家；后端新 jar 重启后，增强 smoke 已验证 `jack/mask/chen` 匹配到 `roomId=7009/sessionId=8009`，三人角色唯一，动态 NPC、对质推进、结算接口均通过，`timelineCount=15`；2026-04-19 已补创作者端浏览器成功截图，覆盖列表、详情、总览、角色、剧情、线索和发布页 AI 评估成功态；同日重跑 `python tmp\verify_lamp_contract_player_browser_actions.py`，最新复跑中三名玩家从浏览器进入 `sessionId=8007` 并提交调查/说话/使用线索动作；`python tmp\verify_lamp_contract_tts_browser.py` 验证局内 TTS API 调用；`python tmp\verify_lamp_contract_three_scene.py` 验证玩家会话页 Three.js 轻场景、NPC/线索点位和非空 WebGL canvas；Three.js 卡片已按反馈改为跟随系统 `--larp-*` 主题变量，并增强地砖、祠堂背墙、供桌旧契和角色锚点 | 当前已具备接口脚本、创作者浏览器、玩家浏览器动作、结算页、TTS API 和 Three.js 基础轻场景证据；严格进入剧情图 `node-ending` 仍未作为单独状态字段验证；3D 场景只能写基础轻场景，不能写完整高拟真空间；图片生成模型不属于当前最低实现方案 | P0 | 录屏时补充一次从对质到结算和 Three.js 场景区的完整讲解，并说明当前运行态以 `stage-confrontation + settlementReady` 收束 |
| 16 | 《灯影旧契》局内动态 NPC 应使用剧本内 NPC，而不是默认兜底 NPC | 已验证 | 数据库 `script_role` 已确认 `script_version_id=15` 有 `更夫阿戚`、`小掌柜周循`，`role_type=NPC`；后端已补 `NPC -> AI_NPC` 归一化和《灯影旧契》结算回归，`mvn ... "-Dtest=LarpPlayerServiceMainFlowTest,LarpInternalAiServiceImplTest" test` 已通过 `31/31`；后端新 jar 重启后执行 `node triflow-web/scripts/run-lamp-contract-player-smoke.mjs` 已通过，NPC 摘要和回复均来自 `更夫阿戚/小掌柜周循`，结果写入 `output/lamp-contract-player-smoke-result.json`；2026-04-19 前端 adapter 已兼容 `roleType=NPC` 并在浏览器角色页显示为 `AI_NPC`，`roles.png` 显示 `当前 AI NPC：2 位`；同日 `python tmp\verify_lamp_contract_player_browser_actions.py` 通过，玩家浏览器动作链路中小掌柜和更夫回复均写入时间线 | 当前证据覆盖数据库、接口、前端角色页和玩家浏览器局内动作；后续若清 Redis 或重建样例，需要重新跑样例创建与 smoke | P0 | 清环境或重建剧本后，先跑 `create-lamp-contract-sample.mjs` 和玩家 smoke 再录屏 |
| 17 | 登录后默认使用系统全屏能力，普通用户首页不显示审核卡，暗夜模式子菜单文字对比度不足 | 部分已验证 | 已新增内容全屏偏好 `layout-preferences.ts` 并在登录成功后调用；首页审核卡按 `larp:admin:review-queue:list` 权限过滤；暗夜模式子菜单激活态改为更高对比变量；`pnpm vitest run apps/web-admin/src/larp/__tests__ --dom` 已通过 `62/62`，覆盖全屏偏好和首页权限逻辑 | 暗夜模式颜色属于 CSS 视觉修复，仍建议浏览器人工检查一次；内容全屏采用系统现有 header/sidebar 隐藏偏好，不是浏览器原生 Fullscreen API | P0 | 录屏前用普通用户和管理员各登录一次，确认首页卡片和暗夜菜单视觉效果 |
| 18 | 默认固定的数据分析页面顶部标签不需要保留 | 已验证 | 已移除静态路由 `/analytics` 的 `meta.affixTab`，同步取消 `init.sql`、`larp_menu_patch.sql` 和 mock 菜单中的 `/analytics` 固定配置；`pnpm vitest run apps/web-admin/src/larp/__tests__/larp-entry-experience.test.ts --dom` 已通过 `7/7`，全量 LARP 前端测试 `62/62` 通过 | 已初始化的数据库需要执行 `triflow-server/sql/larp_menu_patch.sql` 中的更新语句或手工更新 `sys_menu.is_affix=0`；不影响用户手动点击 Dashboard/Analytics 页面 | P0 | 若演示库已存在旧数据，先确认 `sys_menu` 中 `/analytics` 的 `is_affix=0` |

## 处理顺序建议

1. 先固化剩余 `P0` 的答辩证据：反馈 10、11、12、14、15、16、17、18 已有自动化或代码证据，下一步重点是录屏、Three.js 场景讲解、人工听音确认和暗夜菜单人工目测。
2. 再处理 `P1`：反馈 4、5、7、13，补齐房间体验、操作流畅度与聊天历史可追溯性。
3. 最后处理 `P2`：反馈 1、3、6、8、9，等原文补齐或主链路稳定后再细化。

## 记录规则

- 每处理完一条反馈，先更新“状态”和“证据”，再补“下一步”。
- 若发现反馈之间存在依赖，优先修上游依赖，再回头验证下游体验。
- 若新反馈与既有反馈重合，直接合并到对应编号下，不重复建新条目。
