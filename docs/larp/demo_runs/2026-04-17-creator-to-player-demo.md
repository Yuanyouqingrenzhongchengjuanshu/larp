# 创作者到玩家完整演示记录：灯影旧契（Review）

## 1. 文档说明

- 当前阶段：`Review`
- 记录日期：`2026-04-17`，`2026-04-19` 补充浏览器取证、玩家真实点击验证与 TTS API 验证
- 演示目标：
  - 模拟新手创作者创建一个至少三人可玩的国风剧本
  - 在提交前使用 AI 可玩性评估发现缺口
  - 创作者选择调整或直接提交
  - 多名玩家组队进入剧本，从探索推进到结算
- 重要边界：
  - 本文档先作为答辩演示记录模板和本轮过程记录
  - 未真实执行的步骤一律标为 `待验证`
  - 真实浏览器、接口、数据库结果需要在执行后补录

## 2. 环境信息

| 项 | 值 | 状态 |
| --- | --- | --- |
| 仓库 | `E:\Users\86186\Desktop\grauduation_code\triflow-main` | 已确认 |
| 后端 | `127.0.0.1:7100` | 当前监听 PID `24172`，Java 进程可用 |
| 前端 | `127.0.0.1:7200` | 当前监听 PID `4540`；玩家端开局、会话、结算页、三人真实点击动作与 TTS API 已完成浏览器验证；创作者端列表、详情、总览、角色、剧情、线索、发布页 AI 评估成功态已完成浏览器验证 |
| AI Service | `127.0.0.1:8001` | 当前监听 PID `24612`；发布页浏览器 AI 评估成功态已重跑通过 |
| 创作者账号 | `jack / root` | 接口脚本已登录验证 |
| 玩家账号 | `jack / root`、`mask / root`、`chen / root` | 三人 smoke 已登录验证 |
| 管理员账号 | `admin / root` | 接口脚本已登录验证 |

## 3. 剧本信息

| 项 | 值 |
| --- | --- |
| 剧本名 | 灯影旧契 |
| 人数 | 3 人 |
| 玩家角色 | 沈砚、陆青瓷、韩知微 |
| AI NPC | 更夫阿戚、小掌柜周循 |
| 主线 | 春灯闭市 -> 账册追问 -> 祠灯对质 -> 契尽收束 |
| 结局路径 | 真相成立、错判收束 |
| 内容来源 | `docs/larp/demo_script_three_player_lamp_contract.md` |

## 4. 创作者演示步骤

| 步骤 | 预期操作 | 预期结果 | 实际结果 | 状态 |
| --- | --- | --- | --- | --- |
| 1 | 进入创作台，新建《灯影旧契》主档 | 创建成功并进入版本总览 | 接口脚本已创建，`scriptId=14`；浏览器列表、详情、总览页已读回 | 脚本验证，浏览器展示验证 |
| 2 | 在角色页录入 3 名玩家角色和 2 名 AI NPC | 角色保存成功，版本总览角色数更新 | 数据库已存在 3 名玩家角色与 2 名 NPC，`versionId=15`；浏览器角色页已读回 5 名角色，`AI_NPC=2` | 脚本验证，浏览器展示验证 |
| 3 | 在剧情页录入 4 个节点和 4 条分支 | 剧情图保存成功，分支可见 | 接口脚本已保存 4 个阶段与 4 条分支；浏览器剧情页已展示 `node-ending` 和 `结局` | 脚本验证，浏览器展示验证 |
| 4 | 在线索页录入 5 条关键线索 | 线索保存成功，线索数更新 | 接口脚本已保存 5 条线索；浏览器线索页已从表单值读回 5 条线索 | 脚本验证，浏览器展示验证 |
| 5 | 在发布页点击 `先做 AI 评估` | 返回评分、等级、缺口、建议和调整入口 | 单测和 HTTP 正例已验证成功路径；2026-04-19 在 `8001` 恢复监听后重跑浏览器脚本成功，截图命中 `READY`、`主档边界`、`玩家角色`、`AI NPC 职责` | 成功路径脚本/API验证，浏览器成功态验证 |
| 6 | 根据评估点击调整剧情/角色/线索 | 跳转到对应工作台页 | 单测已验证剧情跳转；浏览器待验证 | 部分验证 |
| 7 | 点击 `提交发布申请` | 版本进入 `PENDING_REVIEW` | 接口脚本已提交并由管理员审核为 `RELEASED` | 脚本验证，浏览器待验证 |

## 5. 玩家演示步骤

| 步骤 | 预期操作 | 预期结果 | 实际结果 | 状态 |
| --- | --- | --- | --- | --- |
| 1 | 三名玩家登录并进入大厅 | 大厅可见《灯影旧契》 | smoke 已确认脚本大厅可见并三账号可登录；2026-04-19 浏览器动作脚本三账号登录并从剧本详情发起匹配 | 脚本验证，浏览器动作验证 |
| 2 | 三名玩家发起或加入匹配 | 成局并分配三名角色 | smoke 已匹配到 `roomId=7009/sessionId=8009`；2026-04-19 浏览器动作脚本重新成局，最新复跑为 `sessionId=8007`，三名玩家进入同一会话 | 脚本验证，浏览器动作验证 |
| 3 | 进入开局页 | 展示背景、角色信息、NPC 摘要和初始线索 | 三名玩家上下文均返回剧本内 NPC `更夫阿戚`、`小掌柜周循`，浏览器开局页已截图命中沈砚、动态 NPC、错置灯牌、账册第七页撕痕 | 脚本验证，浏览器展示验证 |
| 4 | 进入会话页 | 输入框首屏可用，背景可收放 | 浏览器会话页已截图命中 `祠堂对质`、`更夫阿戚`、`小掌柜周循`、旧契残页、安神散药包、三更口供 | 浏览器展示验证 |
| 5 | 沈砚追问账册第七页 | 小掌柜或系统返回物证验证方向 | `INSPECT` 动作 accepted，`小掌柜周循` 返回 NPC 回复并推进到 `stage-investigation`；浏览器动作脚本已重新提交并截图 | 脚本验证，浏览器动作验证 |
| 6 | 追问更夫三更灯牌 | 更夫确认时间线异常 | `SPEAK` 动作 accepted，`更夫阿戚` 返回三更口供相关回复；浏览器动作脚本已重新提交并截图 | 脚本验证，浏览器动作验证 |
| 7 | 韩知微使用安神散药包 | 系统记录线索核验，不直接定罪 | `USE_CLUE` 动作 accepted，新增旧契残页、安神散药包、三更口供等线索；浏览器动作脚本已重新提交并截图 | 脚本验证，浏览器动作验证 |
| 8 | 对质并指认陆青瓷藏契 | 进入真相成立或错判收束 | 已从 `stage-investigation` 推进到 `stage-confrontation`，阶段名 `祠堂对质`，`settlementReady=true`；会话页浏览器展示和真实动作脚本均已验证 | 脚本验证，浏览器展示验证，浏览器动作验证 |
| 9 | 查看结算页 | 展示结局类型、阵营结果、角色结果 | 结算接口和浏览器结算页均返回 `真相成立`；查明真相阵营胜利、灭证保身阵营失败；沈砚/韩知微达成，陆青瓷未达成；最新浏览器动作局面为 `sessionId=8007` | 脚本验证，浏览器展示验证，浏览器动作验证 |

## 6. 本轮已验证结果

| 验证项 | 命令或依据 | 结果 |
| --- | --- | --- |
| AI 可玩性评估工具红灯 | `python -m unittest ...test_should_evaluate_playability...` | 初始失败，证明现状缺工具链 |
| AI 可玩性评估工具绿灯 | 同一 Python 定向测试 | 已通过，`2/2` |
| 发布页评估入口红灯 | `pnpm test:unit ... -t "playability evaluation"` | 初始失败，证明页面无入口 |
| 发布页评估入口绿灯 | 同一前端定向测试 | 已通过，`1/1` |
| AI 可玩性评估字段兼容红灯 | `python -m unittest tests.test_ai_service_api.AiServiceApiContractTest.test_playability_evaluation_accepts_release_page_payload_shape` | 初始失败，真实 API 入口把完整剧本误判为 `BLOCKED` |
| AI 可玩性评估字段兼容绿灯 | 同一 API 合同测试 | 已通过，发布页字段形态可被评估器读取 |
| AI 可玩性评估硬门槛红灯 | `python -m unittest tests.test_creator_tool_orchestrator.CreatorToolOrchestratorTest.test_should_not_mark_playability_ready_when_players_or_npcs_are_missing` | 初始失败，人数不足/无 NPC 可能误放行为 `READY` |
| AI 可玩性评估硬门槛绿灯 | 同一工具链反例测试 | 已通过，玩家不足或无 NPC 会被 `BLOCKED` |
| AI service HTTP 正例烟测 | `POST http://127.0.0.1:8001/internal/ai/creator-assist`，`scene=PLAYABILITY_EVALUATION` | 《灯影旧契》返回 `score=95`、`grade=READY`、`operationMode=evaluate_only`、`riskFlag=LOW` |
| AI service HTTP 反例烟测 | 同一接口，`playerCountMin=4` 但只有 3 名玩家且无 NPC | 《缺席旧契》返回 `score=70`、`grade=BLOCKED`、`riskFlag=HIGH`、缺口为“缺少玩家角色；缺少AI NPC 职责” |
| AI service 回归测试 | `python -m unittest tests.test_ai_service_api tests.test_creator_tool_orchestrator` | 已通过，`21/21` |
| Web 创作流回归测试 | `pnpm test:unit apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts` | 已通过，`30/30`；仅有 Vitest workspace deprecated 警告 |
| 发布页上下文失败保护 | `pnpm test:unit ... -t "blocks playability evaluation"` | 已通过；版本上下文加载失败时 AI 评估按钮禁用，不发残缺评估请求 |
| 三人剧本写入、评估和审核 | `node triflow-web/scripts/create-lamp-contract-sample.mjs` | 已创建/复用《灯影旧契》，`scriptId=14`、`versionId=15`，AI 评估 `score=95/READY`，审核状态 `RELEASED`，大厅可见 |
| 第三名普通玩家 | `triflow-server/sql/patches/2026-04-17-seed-chen-player-role.sql`，随后 SQL 查询 | 已创建 `chen / root`，`id=5`，绑定普通玩家角色 `3` |
| 三人玩家开局 smoke | `node triflow-web/scripts/run-lamp-contract-player-smoke.mjs`，增强断言前 | 已成局 `roomId=7010/sessionId=8010`，三人角色唯一，三次动作 accepted，`timelineCount=14` |
| 数据库内动态 NPC 数据 | `select ... from script_role where script_version_id=15` | 已确认 `更夫阿戚`、`小掌柜周循` 存在，`role_type=NPC` |
| 后端 NPC 类型归一与结算回归 | `mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServiceMainFlowTest,LarpInternalAiServiceImplTest" test` | 已通过，`31/31`；覆盖创作者侧 `NPC -> AI_NPC` 归一、持久化线索推进对质、《灯影旧契》专属结算 profile |
| 后端 jar 重启验证 | `mvn -pl base -am -DskipTests package`，随后 `java --enable-preview -jar base\target\base-1.0.0.jar` | 已重新打包并启动，`http://127.0.0.1:7100/doc.html` 返回 `200`，监听 PID `6592` |
| 动态 NPC/对质/结算真实 API 验证 | `node triflow-web/scripts/run-lamp-contract-player-smoke.mjs` | 已通过并写入 `output/lamp-contract-player-smoke-result.json`；`scriptId=14`、`roomId=7009`、`sessionId=8009`、`timeline=15`、`verifiedAt=2026-04-17T15:18:34.649Z` |
| 玩家端浏览器展示验证 | `python tmp/verify_lamp_contract_browser.py` | 已通过；截图为 `output/browser-lamp-contract/opening.png`、`session.png`、`settlement.png`；summary 中 `consoleErrors=[]` |
| 创作者端浏览器展示验证 | `python tmp\verify_lamp_contract_creator_browser.py` | 已通过；截图为 `output/browser-lamp-contract-creator/scripts.png`、`script-detail.png`、`overview.png`、`roles.png`、`plot.png`、`clues.png`、`release-evaluation.png`；summary 中 `consoleErrors=[]`，发布页 AI 评估命中 `READY` |
| 玩家端浏览器真实动作验证 | `python tmp\verify_lamp_contract_player_browser_actions.py` | 已通过；最新复跑生成 `sessionId=8007`，三名玩家从浏览器完成匹配、进入同一会话并提交 `调查`、`说话`、`使用线索` 三类动作；截图与 summary 位于 `output/browser-lamp-contract-player-actions/`，`consoleErrors=[]` |
| 玩家端 TTS API 验证 | `python tmp\verify_lamp_contract_tts_browser.py` | 已通过；覆盖 `朗读全部`、本人提交动作后的 NPC 回复朗读、其他玩家新消息到达后的自动播报；summary 为 `output/browser-lamp-contract-tts/tts-browser-verification-summary.json`，`speakCallCount=3`，`consoleErrors=[]` |
| 前端 NPC 类型兼容回归 | `pnpm -C triflow-web exec vitest run apps/web-admin/src/api/larp/creator-adapter.test.ts` | 已通过，`3/3`；覆盖浏览器发现的 `roleType=NPC` 需归一显示为 `AI_NPC` |

## 7. 发现的问题与待修复项

| 问题 | 影响 | 优先级 | 下一步 |
| --- | --- | --- | --- |
| 玩家局内是否严格推进到 `ENDING` 节点仍待确认 | 创作者剧情图浏览器已展示 `node-ending/结局`；本轮玩家 smoke 已验证到 `stage-confrontation` 并可读结算，但未从玩家浏览器手动推进到终局节点 | P1 | 浏览器局内继续从对质到终局，并核对 timeline、stage、settlement |
| TTS 仍需人工听音确认 | 已用浏览器脚本验证页面调用 Web Speech API，但 headless 自动化无法证明系统扬声器实际可听 | P2 | 答辩录屏前在本机浏览器手动打开朗读，确认输出设备和音量 |
| 发布页 AI 评估依赖本地 AI service 可用 | 2026-04-19 已在 `8001` 恢复监听后重跑成功；若演示前 AI service 停止，发布页会回到失败态 | P1 | 演示前检查 `8001` 监听并重跑创作者端浏览器脚本 |

## 8. 答辩可讲述版本

1. 平台首先服务新手创作者，他可以按主档、角色、剧情、线索、发布申请的顺序完成剧本。
2. AI 辅助不是直接替创作者覆盖内容，而是在各页面生成候选，创作者决定是否采纳。
3. 当创作者认为剧本完成后，可以在发布页触发 AI 可玩性评估。
4. 评估会检查人数、角色、NPC 职责、线索链、剧情阶段、分支和结束条件。
5. 创作者可以根据评估结果跳回角色、剧情或线索页继续修改，也可以直接提交发布申请。
6. 玩家侧从大厅选择剧本，完成组队匹配后进入开局页和会话页。
7. 局内玩家通过发言、调查和使用线索推动剧情，AI NPC 按角色职责提供口供和验证。
8. 最后系统进入结算，展示结局、阵营结果和角色结果，形成从创作到游玩的完整闭环。
