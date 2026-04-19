# Larp Creator Workbench Optimization Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use `executing-plans` to implement this plan task-by-task.

**Goal:** Reduce creator workbench navigation cost by making `version-overview` the real creation hub, while ensuring all future script creation and visibility rules remain correct.

**Architecture:** Keep the existing multi-page workbench structure, but shift the main flow to `创作台 -> 版本工作台总览 -> 具体工作区`. Do not merge roles/plot/clues/AI/release into one giant page. Use front-end restructuring and retain the new server-side creator guards so future records always write `creator_id` and respect creator visibility.

**Tech Stack:** Vue 3 + TypeScript + Element Plus + Pinia, Java + Spring Boot 3, MySQL 8.0, Vitest, JUnit 5

---

### Task 1: Lock the Next UX Change with Failing Tests

**Files:**
- Modify: `triflow-web/apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workflow.test.ts`

**Step 1: Write the failing test**

Add assertions for these behaviors:

```ts
expect(wrapper.get('[data-testid="open-workbench-script_1001"]').text()).toContain('进入工作台');
await wrapper.get('[data-testid="open-workbench-script_1001"]').trigger('click');
expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2001/overview');
```

```ts
expect(wrapper.text()).toContain('剧本基础信息');
expect(wrapper.text()).toContain('版本历史与高级管理');
expect(wrapper.get('[data-testid="go-script-history"]').attributes('data-to'))
  .toBe('/creator/scripts/script_1001');
```

**Step 2: Run test to verify it fails**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `FAIL`
- Missing `open-workbench-*` selector or missing “剧本基础信息/版本历史与高级管理” text

**Step 3: Implement the minimal UI change**

Do not touch back-end APIs in this task.

**Step 4: Run test to verify it passes**

Run the same command again.

Expected:
- `PASS`

---

### Task 2: Make `version-overview` the Primary Creator Hub

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-overview/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workbench-layout.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-theme.css`

**Step 1: Add a script summary card to `version-overview`**

Render the current script context near the top:

```vue
<article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
  <h2 class="text-lg font-medium">剧本基础信息</h2>
  <dl class="mt-4 grid gap-4 md:grid-cols-2">
    <div>
      <dt class="text-sm text-[var(--el-text-color-secondary)]">剧本标题</dt>
      <dd class="mt-2 font-medium">{{ scriptSummary.title || '待确认' }}</dd>
    </div>
  </dl>
</article>
```

**Step 2: Add an action cluster for the main flow**

Expose flat actions only:

- `进入剧情编排`
- `进入 AI 起稿`
- `进入角色设定`
- `进入线索定义`
- `查看版本历史与高级管理`

Do not hide the existing left-side workbench navigation.

**Step 3: Add a “当前缺口” checklist**

Use existing workspace counts to compute missing work:

```ts
const missingItems = computed(() => {
  const items: string[] = [];
  if ((workspace.value?.roleCount ?? 0) === 0) items.push('角色设定未完成');
  if ((workspace.value?.plotNodeCount ?? 0) === 0) items.push('剧情编排未完成');
  if ((workspace.value?.clueCount ?? 0) === 0) items.push('线索定义未完成');
  return items;
});
```

**Step 4: Keep the page additive, not destructive**

Do not remove:
- existing completion cards
- refresh behavior
- current next-step CTA

**Step 5: Re-run front tests**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `PASS`

---

### Task 3: Downshift `script-detail` into History / Advanced Management

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/scripts/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/script-detail/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workflow.ts`

**Step 1: Change creator list card priority**

For scripts that already have `latestVersionId`:

- primary CTA: `进入工作台`
- secondary CTA: `查看主档`

Fallback only when no editable version exists:

```ts
getCreatorDraftRoute({
  scriptId: String(script.scriptId),
  versionId: script.latestVersionId ? String(script.latestVersionId) : undefined,
})
```

**Step 2: Update copy in `script-detail`**

Reposition this page as:
- `版本历史与高级管理`
- not the default main-flow page

Add a clear button back to current editable overview:

```vue
<button data-testid="back-to-current-overview">返回当前工作台</button>
```

**Step 3: Test the route fallback**

Test case:

```ts
expect(getCreatorDraftRoute({ scriptId: '1001', versionId: '2001' }))
  .toBe('/creator/script-versions/2001/overview');
expect(getCreatorDraftRoute({ scriptId: '1001' }))
  .toBe('/creator/scripts/1001');
```

**Step 4: Re-run front tests**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `PASS`

---

### Task 4: Verification Batch for the Next Build Turn

**Files:**
- No new files in this task

**Step 1: Front-end verification**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `PASS`

**Step 2: Back-end verification**

Run:

```powershell
mvn -pl business/larp-business -am -DskipTests=false "-Dtest=LarpCreatorServiceMainFlowTest,LarpCreatorServicePersistenceTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

Expected:
- `BUILD SUCCESS`
- targeted creator tests all pass

**Step 3: Browser verification**

Use these accounts:
- `admin / root`
- `jack / root`
- `mask / root`

Check:
- `jack` only sees `jack`’s scripts
- `mask` only sees `mask`’s scripts
- `admin` sees both
- new create flow lands on `/creator/script-versions/{versionId}/overview`
- creator list shows primary `进入工作台`
- overview page shows script summary + quick actions + history link

**Step 4: Database verification**

Run:

```sql
SELECT id, username FROM sys_user WHERE username IN ('admin', 'jack', 'mask');
SELECT id, title, creator_id, current_version_id FROM script ORDER BY id DESC LIMIT 20;
```

Expected:
- new rows have non-null `creator_id`
- future new rows remain non-null and respect creator ownership

---

### Recommended Execution Order

1. Front-end entry behavior tests
2. `version-overview` consolidation
3. `script-detail` downshift
4. Front-end regression
5. Browser + DB verification

### Explicit Non-Goals for This Cycle

- Do not merge all creator workspaces into one page
- Do not redesign role/plot/clue persistence contracts
- Do not add new server APIs unless the existing workspace data proves insufficient
- Do not retroactively repair historical `creator_id IS NULL` records in this cycle
