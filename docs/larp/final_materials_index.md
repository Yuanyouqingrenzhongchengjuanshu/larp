# 最终材料索引

## 1. 先读这三份

| 文件 | 用途 |
| --- | --- |
| `docs/larp/final_completion_dashboard.md` | 冻结项目完成度、边界和答辩截图清单 |
| `docs/larp/taskbook_completion_checklist.md` | 按任务书逐项核对完成度、未达标指标和安全表述 |
| `docs/larp/thesis_support_materials.md` | 论文“系统实现 / 系统测试 / 部署与演示”章节素材 |
| `docs/larp/thesis_diagrams.md` | 论文可用 Mermaid 图：架构、用例、流程、时序、状态、测试证据 |

## 2. 论文章节对应材料

| 论文章节 | 推荐材料 |
| --- | --- |
| 绪论 / 需求来源 | `requirements_from_proposal.md`、`project_overview.md`、`mvp_scope.md` |
| 系统总体设计 | `architecture.md`、`roles_and_flows.md`、`thesis_diagrams.md` |
| 数据库设计 | `db_design.md`、`api_contract.md` |
| 创作者模块实现 | `frontend_pages.md`、`thesis_support_materials.md`、创作者截图 |
| 玩家互动模块实现 | `session_state_contracts.md`、`plot_state_machine.md`、玩家动作截图 |
| AI 互动与 RAG | `ai_interaction_and_rag.md`、`output/local-rag-demo-result.json` |
| 测试与验证 | `test_and_delivery.md`、`final_completion_dashboard.md`、所有 `output/*summary.json` |
| 局限与展望 | `taskbook_completion_checklist.md`、`proposal_completion_audit.md`、`final_completion_dashboard.md` |

## 3. 答辩演示材料

| 演示点 | 文件 / 路径 |
| --- | --- |
| 创作者列表 | `output/browser-lamp-contract-creator/scripts.png` |
| 创作者角色页 | `output/browser-lamp-contract-creator/roles.png` |
| 创作者剧情页 | `output/browser-lamp-contract-creator/plot.png` |
| AI 可玩性评估 | `output/browser-lamp-contract-creator/release-evaluation.png` |
| 玩家动作后时间线 | `output/browser-lamp-contract-player-actions/jack-after-action.png` |
| 玩家结算页 | `output/browser-lamp-contract-player-actions/jack-settlement.png` |
| 四人匹配样例 | `output/night-watch-four-player-smoke-result.json` |
| AI 回复预算 | `output/larp-ai-response-budget-result.json` |
| TTS API 验证 | `output/browser-lamp-contract-tts/jack-tts-enabled.png` |
| Three.js 轻场景 | `output/browser-lamp-contract-three-scene/session-three-scene.png` |
| 分镜原型 | `output/storyboard/lamp-contract-storyboard.png`、`output/storyboard/lamp-contract-storyboard.pdf`；当前为规则/原型式分镜，不写完整多模态资产生成系统 |

## 4. 可复跑验证命令

| 目标 | 命令 |
| --- | --- |
| 玩家前端主链路单测 | `pnpm vitest run apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts --dom`，工作目录 `triflow-web` |
| Three.js 浏览器取证 | `python tmp\verify_lamp_contract_three_scene.py`，工作目录仓库根目录 |
| LARP 前端入口体验与固定标签回归 | `pnpm vitest run apps/web-admin/src/larp/__tests__/larp-entry-experience.test.ts --dom`，工作目录 `triflow-web` |
| LARP 前端全量回归 | `pnpm vitest run apps/web-admin/src/larp/__tests__ --dom`，工作目录 `triflow-web` |
| 终局证据 | `node triflow-web/scripts/verify-lamp-contract-ending-evidence.mjs` |
| 工具函数测试 | `node --test triflow-web/scripts/larp-local-demo-utils.test.mjs` |
| 四人匹配 smoke | `node triflow-web/scripts/run-night-watch-four-player-smoke.mjs` |
| AI 回复预算采样 | `node triflow-web/scripts/measure-larp-ai-response-budget.mjs` |
| 分镜 PDF/PNG 导出测试 | `python -m unittest tests.test_storyboard_asset_generator`，工作目录 `triflow-ai-service` |
| 创作者浏览器取证 | `python tmp\verify_lamp_contract_creator_browser.py` |
| 玩家浏览器动作取证 | `python tmp\verify_lamp_contract_player_browser_actions.py` |
| TTS 浏览器取证 | `python tmp\verify_lamp_contract_tts_browser.py` |

## 5. 论文中建议避免的表述

- 避免写“系统全部完成并可上线”。
- 避免写“响应时间达到 2 秒以内”。
- 避免写“已完成真实 Milvus 生产联调”。
- 避免写“已完成 Kubernetes 部署”。
- 避免写“已完成完整高拟真 Three.js 沉浸空间”。
- 避免写“已完成真实用户问卷、A/B 测试和高并发压测”。

## 6. 下一会话入口

下一会话直接读取：

- `docs/larp/next_session_handoff_prompt.md`
- `docs/larp/final_completion_dashboard.md`
- `docs/larp/final_materials_index.md`
