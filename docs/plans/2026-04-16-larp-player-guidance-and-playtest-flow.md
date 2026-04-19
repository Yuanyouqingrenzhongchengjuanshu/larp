# LARP Player Guidance And Playtest Flow Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Strengthen player-side direction guidance so users know how to推进剧情, and produce a complete, testable runbook for the current playable script flow.

**Architecture:** Extend the existing player session/opening context with explicit stage guidance fields instead of relying on free-text hints only. Render those fields in the web player pages near the action box and opening panel, then validate the experience with backend tests, web tests, and a human-readable playtest document based on the currently published script.

**Tech Stack:** Java + Spring Boot 3, Vue 3 + TypeScript, existing LARP VO/DTO contracts, current player web tests, Markdown docs under `docs/larp`.

---

### Task 1: Add structured stage guidance to player context

**Files:**
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/SessionContextVO.java`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/OpeningContextVO.java`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java`
- Test: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpPlayerServiceMainFlowTest.java`

**Step 1: Write the failing test**

Add a focused test that loads a room/session context and asserts new structured fields are present:

```java
@Test
void shouldExposeStageGuidanceInSessionContext() {
    SessionContextVO context = service.getSessionContext(8001L);
    assertThat(context.getStageGuidance()).isNotNull();
    assertThat(context.getStageGuidance().getObjective()).isNotBlank();
    assertThat(context.getStageGuidance().getSuggestedActions()).isNotEmpty();
}
```

**Step 2: Run test to verify it fails**

Run:

```bash
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpPlayerServiceMainFlowTest#shouldExposeStageGuidanceInSessionContext" test
```

Expected: FAIL because `stageGuidance` does not exist yet.

**Step 3: Write minimal implementation**

Add a nested VO in both opening and session contexts:

```java
@Data
public static class StageGuidance {
    private String objective;
    private String nextStepHint;
    private List<String> suggestedActions;
    private List<String> suggestedTargets;
    private List<String> suggestedClues;
}
```

Populate it inside `LarpPlayerServiceImpl` from current stage, visible clues, available NPC summaries, and recent events. Keep it deterministic. Do not ask the model for this data.

Guidance rules for MVP:
- `夜巡导入`: encourage `SPEAK`, identify the first NPC to问口供, surface the first clue title if available
- `调查追问`: encourage `INSPECT`, point to conflicting testimonies and clue cross-checks
- `祠堂对质`: encourage `USE_CLUE` and public accusation / camp declaration

**Step 4: Run test to verify it passes**

Run the same Maven command and confirm PASS.

**Step 5: Commit**

```bash
git add triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/SessionContextVO.java triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/vo/OpeningContextVO.java triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpPlayerServiceMainFlowTest.java
git commit -m "feat: add structured player stage guidance"
```

### Task 2: Surface guidance in the player web pages

**Files:**
- Modify: `triflow-web/apps/web-admin/src/api/larp/types.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/player/opening/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/player/session/index.vue`
- Test: `triflow-web/apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts`

**Step 1: Write the failing test**

Add a web test asserting the new guidance fields are rendered:

```ts
it('renders structured stage guidance and next-step hints', async () => {
  expect(screen.getByText('阶段目标')).toBeInTheDocument();
  expect(screen.getByText('下一步建议')).toBeInTheDocument();
  expect(screen.getByText('推荐动作')).toBeInTheDocument();
});
```

**Step 2: Run test to verify it fails**

Run:

```bash
pnpm -F @triflow/web-admin test -- larp-player-flow
```

Expected: FAIL because the page does not render these sections yet.  
If the local unit environment still lacks `jsdom`, record the failure cause and continue with build + browser verification in Task 4.

**Step 3: Write minimal implementation**

In `types.ts`, add:

```ts
stageGuidance?: {
  objective?: string;
  nextStepHint?: string;
  suggestedActions?: string[];
  suggestedTargets?: string[];
  suggestedClues?: string[];
};
```

In `opening/index.vue`:
- Add a compact, collapsible “开局行动建议” panel under opening narrative.
- Render `objective`, `nextStepHint`, `suggestedTargets`.

In `session/index.vue`:
- Add a “阶段目标 / 下一步建议 / 推荐动作 / 推荐对象 / 推荐线索” card directly above the action textarea.
- Keep the existing sidebar guide, but move the highest-signal guidance next to the action input so the player does not have to hunt for it.

**Step 4: Run verification**

Run:

```bash
pnpm -F @triflow/web-admin build
```

Then open the real page and verify:
- `/player/opening`
- `/player/sessions/<sessionId>`

Expected:
- Guidance card visible without scrolling the sidebar
- Guidance changes when stage changes
- Recommended actions align with allowed actions

**Step 5: Commit**

```bash
git add triflow-web/apps/web-admin/src/api/larp/types.ts triflow-web/apps/web-admin/src/views/larp/player/opening/index.vue triflow-web/apps/web-admin/src/views/larp/player/session/index.vue triflow-web/apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts
git commit -m "feat: surface player stage guidance in web flow"
```

### Task 3: Tie action feedback to actionable next steps

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/player/session/index.vue`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpInternalAiServiceImpl.java`
- Modify: `triflow-ai-service/app/adapters/openai_compatible_adapter.py`
- Test: `triflow-ai-service/tests/test_ai_service_api.py`
- Test: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpInternalAiServiceImplTest.java`

**Step 1: Write the failing tests**

Add assertions that `sceneAction` and `replyText` for each action class include an actionable next-step cue:

```python
self.assertIn("下一步", payload["replyText"])
```

```java
assertThat(vo.getSceneAction().getActionLabel()).isNotBlank();
```

**Step 2: Run tests to verify they fail**

Run:

```bash
E:\\Developer\\miniconda3\\envs\\triflow-ai-service\\python.exe -m unittest triflow-ai-service/tests/test_ai_service_api.py
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpInternalAiServiceImplTest" test
```

Expected: FAIL because replies are not guaranteed to include explicit next-step cues.

**Step 3: Write minimal implementation**

Adjust the NPC tool/fallback output so each response family includes one concise next-step cue:
- `GUIDE_PLAYER`: where to start next
- `ANSWER_INVESTIGATION`: what contradiction to continue checking
- `REACT_TO_CLUE`: what public challenge or follow-up question to raise next

On the web page, render this cue as a small “建议立即执行” line in the action feedback card when available.

**Step 4: Run verification**

Run:

```bash
E:\\Developer\\miniconda3\\envs\\triflow-ai-service\\python.exe -m unittest discover -s triflow-ai-service/tests
mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpInternalAiServiceImplTest" test
pnpm -F @triflow/web-admin build
```

Expected:
- All tests pass
- Player action feedback becomes directly actionable, not just descriptive

**Step 5: Commit**

```bash
git add triflow-ai-service/app/adapters/openai_compatible_adapter.py triflow-ai-service/tests/test_ai_service_api.py triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpInternalAiServiceImpl.java triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/LarpInternalAiServiceImplTest.java triflow-web/apps/web-admin/src/views/larp/player/session/index.vue
git commit -m "feat: add actionable next-step cues to npc feedback"
```

### Task 4: Produce a full playtest runbook for the published four-player script

**Files:**
- Modify: `docs/larp/night_watch_player_handoff.md`
- Create: `docs/larp/night_watch_full_playtest_flow.md`

**Step 1: Draft the runbook skeleton**

Create a new doc with these sections:

```md
# 夜巡血簿完整测试流程
## 1. 适用版本与入口
## 2. 开局信息
## 3. 第一阶段：夜巡导入
## 4. 第二阶段：调查追问
## 5. 第三阶段：祠堂对质
## 6. 可成立的结局路径
## 7. 失败/卡关信号
## 8. 评分与结束判定
## 9. 测试检查清单
```

**Step 2: Fill it from current published script**

Base the content only on currently verified materials:
- `docs/larp/night_watch_player_handoff.md`
- `docs/larp/demo_script_night_watch_package.md`
- current room runtime behavior already validated in browser/API

Do not invent unsupported branches. Mark unsupported or runtime-not-consumed content as `待确认`.

**Step 3: Update the handoff doc**

Add links to the new runbook and add a short “当前玩家线测试入口” section with:
- recommended script
- minimum players
- expected NPCs
- what is already wired into runtime
- what is still `待确认`

**Step 4: Verify the doc against the product**

Checklist:
- Every stage in the doc maps to a real page or real runtime stage name
- Every NPC mentioned is visible in runtime or creator data already verified
- Every completion condition is grounded in existing settlement/runtime logic, otherwise mark `待确认`

**Step 5: Commit**

```bash
git add docs/larp/night_watch_player_handoff.md docs/larp/night_watch_full_playtest_flow.md
git commit -m "docs: add full playtest runbook for night watch"
```

### Task 5: Optional follow-up after the above is stable

**Files:**
- Modify later: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpPlayerServiceImpl.java`
- Modify later: player polling endpoints and web session loop

**Step 1: Re-evaluate WebSocket necessity**

Only after Tasks 1-4 are stable, measure whether polling is still the main pain point.

**Step 2: Decision gate**

If players still miss timely updates during multi-user play, open a separate plan for WebSocket. Do not mix it into the current change set.

---

## Verification Summary

Run these commands after all tasks:

```bash
E:\\Developer\\miniconda3\\envs\\triflow-ai-service\\python.exe -m unittest discover -s triflow-ai-service/tests
mvn -pl business/larp-business -am -DskipTests=false test
pnpm -F @triflow/web-admin build
```

Manual verification:
- Open a real four-player room for `夜巡血簿`
- Confirm opening page shows explicit stage guidance
- Confirm session page shows actionable next-step guidance near the input box
- Confirm `SPEAK / INSPECT / USE_CLUE` each produce different feedback plus a concrete next-step cue
- Confirm the new playtest doc matches runtime stage names and settlement behavior
