# LARP Requirement Alignment Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Bring the project evidence and remaining implementation work into alignment with the opening report and taskbook requirements, with diagrams deferred.

**Architecture:** Use a fact-first closure path: freeze requirement status, close the functional gaps that can be verified locally, then update delivery evidence. The work prioritizes the MVP chain `creator -> review -> matching -> session -> AI NPC -> plot progression -> settlement`, and avoids claiming unverified Milvus, Kubernetes, or sub-2-second performance results.

**Tech Stack:** Spring Boot 3 / Java, FastAPI / Python 3.9+, Vue 3, Three.js, MySQL 8.0, Redis, local verification scripts, Maven, Vitest, Python unittest, Node test scripts.

---

## Scope

### In Scope

- Align implemented functions against the opening report and taskbook hard requirements.
- Prioritize functional evidence over diagrams.
- Add or update verification scripts where evidence is missing.
- Keep thesis wording safe: only verified facts are written as completed.
- Prefer 4-person `夜巡血簿` verification before attempting broad `4-8` claims.

### Deferred

- System architecture diagram rendering.
- Functional flowchart rendering.
- ER diagram rendering.
- Kubernetes production deployment.
- Production-grade Milvus knowledge base governance.
- Full model fine-tuning or GPT-class training claims.
- High-fidelity Three.js virtual world.

## Requirement Closure Order

1. Freeze the current requirement status and forbidden claims.
2. Verify `4` person matching with `夜巡血簿`; do not claim full `4-8` until more samples exist.
3. Add matching elapsed-time evidence and average calculation.
4. Re-measure AI / action latency with a clear budget definition; do not force a false `<=2s` claim.
5. Reconfirm script creation, storyboard export, AI NPC interaction, branch progression, and settlement evidence.
6. Update delivery docs with verified facts only.

---

### Task 1: Freeze Requirement Alignment Status

**Files:**

- Create: `docs/larp/requirement_alignment_status.md`
- Modify: `docs/larp/taskbook_completion_checklist.md`
- Modify: `docs/larp/final_completion_dashboard.md`

**Step 1: Create the alignment status document**

Create a table with these columns:

- `任务书/开题报告要求`
- `当前证据`
- `状态`
- `下一步动作`
- `论文安全写法`

Use these status values only:

- `已验证`
- `基本完成`
- `部分完成`
- `未验证`
- `待确认`

**Step 2: Mark the non-negotiable gaps**

The document must explicitly mark these as not fully completed unless later verification changes the evidence:

- `AI 对话响应延迟 <= 2 秒`: `未验证/未达标`
- `4-8 人组队匹配`: `部分完成`
- `平均匹配时长 <= 3 分钟`: `未验证`
- `真实 Milvus 生产联调`: `待确认`
- `Kubernetes 部署`: `待确认`
- `>= 5 分钟演示视频`: `未完成`
- `正式毕业论文成稿`: `未完成`

**Step 3: Search for unsafe wording**

Run:

```powershell
rg "全部完成|全部指标|可直接上线|响应.*2.*达标|Milvus.*生产|Kubernetes.*完成|高拟真|已训练.*模型" docs/larp
```

Expected:

- Existing safe warnings may appear.
- Any positive completion claim without evidence must be corrected.

**Step 4: Update checklist and dashboard**

Update `taskbook_completion_checklist.md` and `final_completion_dashboard.md` so they point to `requirement_alignment_status.md` as the current source of truth.

**Verification:**

```powershell
rg "requirement_alignment_status" docs/larp
rg "不能写|待确认|未验证|未达标" docs/larp/requirement_alignment_status.md
```

Expected:

- New status document is discoverable.
- High-risk requirements are explicitly bounded.

---

### Task 2: Verify 4-Person Matching With `夜巡血簿`

**Files:**

- Modify: `triflow-web/scripts/create-night-watch-sample.mjs`
- Create: `triflow-web/scripts/run-night-watch-four-player-smoke.mjs`
- Modify: `triflow-web/scripts/larp-local-demo-utils.mjs`
- Test: `triflow-web/scripts/larp-local-demo-utils.test.mjs`
- Test: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpPlayerServicePersistenceTest.java`

**Step 1: Write the Java failing test**

Add a test that creates or loads a 4-player `夜巡血簿` style persisted script and verifies:

- `playerCountMin == 4`
- `playerCountMax == 4`
- four match tickets can form one room
- four assigned roles are unique
- opening context contains four player roles
- opening context uses persisted script title / stage / visible clue data

Run:

```powershell
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServicePersistenceTest" test
```

Expected before implementation:

- FAIL if current runtime cannot prove the 4-player path.

**Step 2: Implement the minimal 4-player runtime support if the test fails**

Only change player matching/runtime code if the test reveals a real gap. Candidate files to inspect first:

- `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java`
- `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/runtime/*`

Rules:

- Do not special-case only the title unless existing code already uses that pattern.
- Prefer `script.playerCountMin/playerCountMax` and persisted roles.
- Keep role assignment deterministic enough for tests.

**Step 3: Add Node smoke script**

Create `run-night-watch-four-player-smoke.mjs` to:

- ensure or create the `夜巡血簿` sample
- log in four player accounts
- create four match tickets for the same script
- poll until `MATCHED`
- assert all four players enter the same `roomId/sessionId`
- assert assigned role count is `4`
- submit one action
- write `output/night-watch-four-player-smoke-result.json`

Output JSON must include:

```json
{
  "status": "PASS",
  "scriptTitle": "夜巡血簿",
  "playerCount": 4,
  "uniqueRoleCount": 4,
  "matchElapsedMs": 0,
  "matchedWithinThreeMinutes": true,
  "roomId": 0,
  "sessionId": 0,
  "verifiedAt": ""
}
```

**Step 4: Add average matching helper**

In `larp-local-demo-utils.mjs`, add a helper such as:

```js
export function summarizeMatchDurations(durations) {
  if (!durations.length) {
    return { count: 0, averageMs: null, averageSeconds: null, withinThreeMinutes: false };
  }
  const averageMs = durations.reduce((sum, item) => sum + item, 0) / durations.length;
  return {
    count: durations.length,
    averageMs,
    averageSeconds: averageMs / 1000,
    withinThreeMinutes: averageMs <= 180000,
  };
}
```

**Step 5: Test the helper**

Run:

```powershell
node --test triflow-web/scripts/larp-local-demo-utils.test.mjs
```

Expected:

- PASS, including average matching duration cases.

**Step 6: Run the 4-player smoke**

Run only after local Server/Web/AI dependencies are available:

```powershell
node triflow-web/scripts/create-night-watch-sample.mjs
node triflow-web/scripts/run-night-watch-four-player-smoke.mjs
```

Expected:

- `output/night-watch-four-player-smoke-result.json`
- `status=PASS`
- `playerCount=4`
- `uniqueRoleCount=4`
- `matchedWithinThreeMinutes=true` if the local sample supports it.

---

### Task 3: Define Matching Evidence Without Overclaiming `4-8`

**Files:**

- Modify: `docs/larp/taskbook_completion_checklist.md`
- Modify: `docs/larp/proposal_completion_audit.md`
- Modify: `docs/larp/test_and_delivery.md`

**Step 1: Update status after Task 2**

If 4-player smoke passes, write:

- `4 人样例局已验证`
- `4-8 人完整区间仍待更多样本验证`

Do not write:

- `已完成 4-8 人匹配`
- `平均匹配时长稳定 <= 3 分钟`

unless repeated 4/6/8 person samples exist.

**Step 2: Add evidence reference**

Reference:

- `output/night-watch-four-player-smoke-result.json`
- Java test name
- Node smoke command

**Verification:**

```powershell
rg "夜巡血簿|4 人|4-8|3 分钟|night-watch-four-player" docs/larp
```

Expected:

- The evidence is findable.
- The wording preserves the distinction between 4-person evidence and 4-8-person requirement.

---

### Task 4: Reframe AI Latency as Measurement + Optimization Backlog

**Files:**

- Modify: `triflow-web/scripts/measure-lamp-contract-action-latency.mjs`
- Create: `triflow-web/scripts/measure-larp-ai-response-budget.mjs`
- Modify: `docs/larp/test_and_delivery.md`
- Modify: `docs/larp/requirement_alignment_status.md`

**Step 1: Define timing fields**

The latency result should separate:

- `clientActionSubmitMs`
- `serverActionHandlingMs`
- `aiNpcResponseMs`
- `totalActionToVisibleTimelineMs`

If exact split is not possible yet, write `null` and mark the missing instrumentation as `待确认`.

**Step 2: Add a budget script**

Create a script that calls available local endpoints and writes:

```json
{
  "status": "PASS",
  "latencyGoalMs": 2000,
  "goalDefinition": "待确认：首字时间 / 完整回复 / 动作提交全链路",
  "samples": [],
  "p50Ms": 0,
  "p95Ms": 0,
  "meetsTwoSecondGoal": false,
  "notes": ["未达标时写优化方向，不写完成"]
}
```

**Step 3: Update docs with measured evidence**

Use the measured values. If p95 remains greater than `2000ms`, keep the status as `未达标`.

**Verification:**

```powershell
node triflow-web/scripts/measure-larp-ai-response-budget.mjs
rg "p50|p95|<= 2 秒|未达标" docs/larp/test_and_delivery.md docs/larp/requirement_alignment_status.md
```

Expected:

- Latency evidence is explicit.
- No doc claims `<= 2 秒` is already achieved unless the measured result supports it.

---

### Task 5: Reconfirm Storyboard and Export Requirement

**Files:**

- Test: `triflow-ai-service/tests/test_storyboard_asset_generator.py`
- Modify: `docs/larp/requirement_alignment_status.md`
- Modify: `docs/larp/final_materials_index.md`

**Step 1: Run existing storyboard test**

Run:

```powershell
python -m unittest tests.test_storyboard_asset_generator
```

Working directory:

```powershell
triflow-ai-service
```

Expected:

- PASS.
- Existing outputs remain available:
  - `output/storyboard/lamp-contract-storyboard.json`
  - `output/storyboard/lamp-contract-storyboard.png`
  - `output/storyboard/lamp-contract-storyboard.pdf`

**Step 2: Update alignment status**

Write:

- `分镜脚本生成 + PDF/PNG 导出：基本完成`
- `当前为规则/原型式分镜，不写完整多模态资产生成系统`

**Verification:**

```powershell
Test-Path output/storyboard/lamp-contract-storyboard.png
Test-Path output/storyboard/lamp-contract-storyboard.pdf
rg "分镜|PDF|PNG|规则原型" docs/larp/requirement_alignment_status.md docs/larp/final_materials_index.md
```

Expected:

- Export evidence exists.
- Wording is bounded.

---

### Task 6: Reconfirm Runtime Consumes Creator Script Data

**Files:**

- Test: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpPlayerServicePersistenceTest.java`
- Modify if needed: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java`
- Modify if needed: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/runtime/*`

**Step 1: Add or strengthen persistence test**

Verify for `夜巡血簿`:

- opening stage comes from persisted `plot_node`
- visible clues come from persisted `plot_clue`
- branch transition text comes from persisted `plot_branch`
- settlement includes four role outcomes

**Step 2: Run the focused Java test**

```powershell
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServicePersistenceTest" test
```

Expected:

- PASS after any required implementation adjustment.

**Step 3: Update docs**

Only after the test passes, write:

- `运行态已验证读取创作者版本的节点、线索、分支数据`

If the test cannot prove it, write:

- `运行态对创作者版本数据的完整消费仍待确认`

---

### Task 7: Consolidated Verification

**Files:**

- Modify: `docs/larp/test_and_delivery.md`
- Modify: `docs/larp/final_completion_dashboard.md`
- Modify: `docs/larp/final_materials_index.md`

**Step 1: Run focused verification commands**

Run:

```powershell
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServicePersistenceTest,LarpPlayerServiceMainFlowTest,LarpInternalAiServiceImplTest" test
```

Run:

```powershell
node --test triflow-web/scripts/larp-local-demo-utils.test.mjs
```

Run:

```powershell
python -m unittest tests.test_storyboard_asset_generator tests.test_local_latency_report tests.test_local_rag_demo tests.test_npc_memory_main_flow
```

Working directory for the Python command:

```powershell
triflow-ai-service
```

Run only if local app services are up:

```powershell
node triflow-web/scripts/run-night-watch-four-player-smoke.mjs
node triflow-web/scripts/measure-larp-ai-response-budget.mjs
```

**Step 2: Update test evidence table**

Record exact commands, pass/fail, and output files.

**Step 3: Keep build/typecheck boundary unchanged unless actually fixed**

If full typecheck/build still fail due to existing debt, keep that in the docs. Do not claim production build success.

---

## Plan Engineering Review Notes

- The work correctly prioritizes functional alignment over diagrams.
- The first risky assumption is that `夜巡血簿` can serve as the 4-player evidence path. This is acceptable as a P0 local verification target, but it must not be generalized to `4-8` without additional samples.
- The second risky assumption is the `<=2s` latency target. Treat it as a measurement and optimization target, not as a completion claim.
- The third risky assumption is runtime plot fidelity. Tests must prove persisted creator nodes/clues/branches are consumed before docs claim it.
- No high-risk destructive operations are planned. Do not run cleanup scripts or delete volumes while executing this plan.

## Completion Criteria

This plan is complete when:

- `docs/larp/requirement_alignment_status.md` exists and is referenced by the checklist/dashboard.
- A 4-player `夜巡血簿` verification either passes with evidence or remains explicitly marked as blocked.
- Matching time evidence is recorded without overclaiming the full `4-8` range.
- AI latency evidence is recorded with p50/p95 and honest pass/fail status against `2s`.
- Storyboard PDF/PNG evidence remains verified.
- Runtime creator-data consumption is covered by Java tests or marked as pending.
- Delivery docs point to concrete evidence files and avoid unverified completion claims.
