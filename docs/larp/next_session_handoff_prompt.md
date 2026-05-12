# 任意新会话交接提示词

将下面整段复制给任意新的 Codex/代码助手会话即可继续：

```text
你在仓库 E:\Users\86186\Desktop\grauduation_code\triflow-main 继续工作。当前目标是完成沉浸式国风剧本杀毕业设计项目收尾：保证项目完成度口径可靠，整理论文/答辩材料，不要无证据宣称“全部完成/上线/性能达标”。

必须遵守：
- 这是 dirty worktree，禁止 git reset/checkout/清理既有改动。
- 不要回退用户或前面会话已有文件。
- 任何“通过/完成”结论必须先跑验证命令并读取输出。
- 高风险操作如重启数据库、删除数据、清理 Redis、重建样例、Docker/K8s 部署前先说明影响面。
- 论文写法默认不展示长代码，优先用接口表、状态图、流程图、截图和测试证据。

最新完成状态：
- MVP 主链路已经具备论文和答辩演示材料。
- 《灯影旧契》三人可玩闭环已验证：创作者端、玩家端、TTS、Three.js 基础轻场景、终局/结算、动作耗时采样都有证据。
- 《夜巡血簿》四人样例匹配已验证：jack/mask/chen/admin 四名玩家进入同一房间，4 个唯一角色，匹配耗时 4605.64ms，输出 `output/night-watch-four-player-smoke-result.json`。
- AI NPC 回复预算已采样：`/internal/ai/npc/respond` 三个样本 status=PASS，p50=2811.13ms、p95=10200.14ms，`meetsTwoSecondGoal=false`，输出 `output/larp-ai-response-budget-result.json`。
- 故事板资产生成已验证：`python -m unittest tests.test_storyboard_asset_generator` 通过，`output/storyboard/lamp-contract-storyboard.png/.pdf/.json` 均存在。
- 完成度口径新增统一源：`docs/larp/requirement_alignment_status.md`；最终仪表盘和任务书核对表均引用它。
- 2026-04-19 已按用户最新反馈确认匹配口径：没有回退整套多人匹配机制，只回退新加的兴趣标签/游戏偏好分池；后端 `buildMatchPoolKey` 只按 `scriptId` 聚合，玩家匹配页不再展示/提交 `interestTags`、`gamePreferences`、`preferredRoleTags`、`teamMode`。
- 2026-04-19 已按用户反馈优化创作台角色设定：角色草稿支持删除确认；“添加玩家角色 / 添加 AI NPC”按钮移动到角色列表底部，避免创作者滚动后再回顶部添加。
- 2026-04-19 已按用户反馈完成前端收尾：
  - 登录成功后调用项目已有内容全屏偏好：隐藏 header/sidebar，不使用浏览器原生 Fullscreen API。
  - 平台首页普通用户不显示治理/审核卡；拥有 `larp:admin:review-queue:list` 的管理员仍可见。
  - 暗夜模式子菜单激活态提高文字和背景对比度。
  - 旧 Dashboard 数据分析页 `/analytics` 不再默认固定到顶部标签栏。
  - 本地演示库 `murder_mystery_game2.sys_menu` 已执行单行更新：`/analytics` / `Analytics` 的 `is_affix=0`。
- 2026-04-19 已修复 LARP 剧情编辑器局部类型错误：`mergeAiCandidate(..., insertAfterTargetNodeId)` 现在会把插入目标参数继续传给 `rewriteSelectedNode`，并新增单测覆盖 rewrite 后继续插入候选节点的分支重映射路径。
- 新增 Three.js 基础轻场景：
  - 组件：triflow-web/apps/web-admin/src/views/larp/player/session/components/session-immersive-scene.vue
  - 接入：triflow-web/apps/web-admin/src/views/larp/player/session/index.vue
  - 依赖：triflow-web/apps/web-admin/package.json 中新增 three / @types/three，pnpm-lock.yaml 已同步
  - 最近根据反馈做过视觉增强：外层卡片跟随 `--larp-*` 系统主题变量，内层保留 WebGL 场景窗口，并补了地砖、祠堂背墙、供桌旧契和角色锚点
  - 浏览器证据：output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json，canvasHasNonEmptyPixels=true
- 完成度和论文材料已整理：
  - docs/larp/final_completion_dashboard.md
  - docs/larp/taskbook_completion_checklist.md
  - docs/larp/thesis_diagrams.md
  - docs/larp/test_and_delivery.md
  - docs/larp/proposal_completion_audit.md
  - docs/larp/thesis_support_materials.md
  - docs/larp/feedback_tracking.md
  - docs/larp/frontend_pages.md
  - docs/larp/project_overview.md
  - docs/larp/session_state_contracts.md
  - docs/larp/repo_scan.md

关键证据文件：
- output/browser-lamp-contract-creator/creator-browser-verification-summary.json
- output/browser-lamp-contract-player-actions/player-browser-actions-summary.json
- output/browser-lamp-contract-tts/tts-browser-verification-summary.json
- output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json
- output/lamp-contract-ending-evidence-result.json
- output/lamp-contract-action-latency-result.json
- output/night-watch-four-player-smoke-result.json
- output/larp-ai-response-budget-result.json
- output/local-rag-demo-result.json
- output/local-demo-latency-result.json
- output/storyboard/lamp-contract-storyboard.png
- output/storyboard/lamp-contract-storyboard.pdf
- output/storyboard/lamp-contract-storyboard.json

最近验证结果：
- pnpm vitest run apps/web-admin/src/larp/__tests__/larp-entry-experience.test.ts --dom：7/7 通过，覆盖 `/analytics` 不再默认固定 tab
- pnpm vitest run apps/web-admin/src/larp/__tests__ --dom：7 个测试文件、63/63 通过
- pnpm vitest run apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts --dom：43/43 通过，覆盖玩家匹配提交不再携带偏好字段、角色底部添加和删除
- pnpm vitest run apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts --dom：12/12 通过
- pnpm vitest run apps/web-admin/src/views/larp/creator/plot-editor.test.ts --dom：12/12 通过
- python tmp\verify_lamp_contract_three_scene.py：通过，生成 Three.js 场景截图和 summary
- node triflow-web/scripts/verify-lamp-contract-ending-evidence.mjs：通过，status=PASS、runtimeStage=stage-confrontation、endingType=真相成立
- node triflow-web/scripts/run-night-watch-four-player-smoke.mjs：通过，status=PASS、playerCount=4、uniqueRoleCount=4、matchElapsedMs=4605.64
- node triflow-web/scripts/measure-larp-ai-response-budget.mjs：通过，status=PASS、p50Ms=2811.13、p95Ms=10200.14、meetsTwoSecondGoal=false
- node --test triflow-web/scripts/larp-local-demo-utils.test.mjs：4/4 通过
- mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServicePersistenceTest,LarpPlayerServiceMainFlowTest,LarpInternalAiServiceImplTest" test：38/38 通过
- python -m unittest tests.test_storyboard_asset_generator tests.test_local_latency_report tests.test_local_rag_demo tests.test_npc_memory_main_flow：18/18 通过
- git diff --check：通过，仅有 Windows LF/CRLF 换行提示
- pnpm --filter @triflow/web-admin run typecheck：失败，仍被仓库既有类型债务阻断；最新输出不再包含 `src/views/larp/creator/plot-editor.ts(383)`，剩余错误集中在 base/system/cms/shared packages 等既有问题
- pnpm --filter @triflow/web-admin run build：失败，卡在既有 jiti / node:module 浏览器外部化问题；错误不指向 Three.js 组件

论文必须保留的边界：
- 按任务书逐项核对，不能说“全部指标已完成”；详见 docs/larp/taskbook_completion_checklist.md。
- 4 人样例局已经验证，但完整 `4-8 人` 覆盖仍未完成；不能写所有人数档位均已达标。
- 平均匹配时长只有单次四人样例 `4605.64ms` 和既有三人演示证据，不能写成稳定统计均值。
- 2026-04-19 已按反馈回退兴趣标签/游戏偏好分池：当前匹配池只按剧本 `scriptId` 聚合；不要写“标签偏好智能匹配已完成”。注意：不要误写成“整套匹配机制回到旧单票据版本”，多人同局、共享房间、四人样例局仍保留。
- 已补前端体验项：登录后默认进入内容全屏偏好、平台首页普通用户不显示审核卡、暗夜模式子菜单激活态提高对比度、旧 Dashboard 数据分析页不再默认固定到顶部标签栏。
- 取消数据分析固定标签涉及：`triflow-web/apps/web-admin/src/router/routes/modules/dashboard.ts`、`triflow-server/sql/init.sql`、`triflow-server/sql/larp_menu_patch.sql`、`triflow-web/apps/backend-mock/utils/mock-data.ts`；当前本地库也已更新为 `is_affix=0`。如果换新数据库或重建库，需执行 `triflow-server/sql/larp_menu_patch.sql` 或手工执行同等 UPDATE。
- Three.js 只能写“基础轻场景承载”，不能写完整高拟真 3D 沉浸空间。
- 图片生成模型不属于当前最低实现方案；不要写“已接入文生图/图片生成模型/自动生成角色立绘或场景图”。
- TTS 只能写 Web Speech API 调用已验证，人工听音仍需录屏前确认。
- 玩家终局不能写 runtime currentStageId=node-ending；正确写法是创作者剧情图有 node-ending/ENDING，玩家 runtime 以 stage-confrontation + settlement 收束。
- 本地动作耗时 p50=3138.29ms、p95=5789.39ms；AI NPC 回复预算 p50=2811.13ms、p95=10200.14ms，不能写 <=2 秒目标达成。
- RAG 可写本地最小闭环和可切换 Milvus adapter，不能写真实 Milvus 生产联调完成。
- Docker Compose 可写配置可解析，不能写容器端到端联调完成。
- Kubernetes、真实用户问卷、A/B 测试、高并发压测仍未完成。

建议下一步：
1. 先重跑关键验证：pnpm vitest run apps/web-admin/src/larp/__tests__ --dom；python tmp\verify_lamp_contract_three_scene.py；node triflow-web/scripts/verify-lamp-contract-ending-evidence.mjs。
2. 如果用户要论文正文，基于 docs/larp/final_completion_dashboard.md、docs/larp/thesis_support_materials.md、docs/larp/thesis_diagrams.md 写，不要扩大事实。
3. 如果用户要答辩材料，优先整理截图清单和演示讲稿，重点展示创作者 AI 评估、玩家三人同局、AI NPC 回复、Three.js 场景、TTS、结算。
4. 如果继续做完成度提升，优先补：5 分钟演示视频、人工听音记录、5-8 人匹配样本、小样本问卷或 3/6/9 人轻量并发样本。
5. 不要优先接图片生成模型；当前最低实现方案不需要，且会引入模型、算力、版权和素材一致性风险。若导师明确要求，再作为独立扩展模块接入。
```
