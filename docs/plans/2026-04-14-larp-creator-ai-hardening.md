# Larp Creator AI Hardening Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use `executing-plans` to implement this plan task-by-task.

**Goal:** Make creator-side AI assistance behave like an in-place creation tool, not a detached page, while making plot generation structurally stable enough for partial insertion without corrupting existing graph data.

**Architecture:** Keep AI assistance embedded inside `script-create`, `version-roles`, `version-plot`, and `version-clues`. Split the work into two batches: first, front-end interaction hardening and shared parsing cleanup; second, a structured plot-AI contract spanning Vue, Spring Boot, and FastAPI so plot candidates are generated and merged with explicit semantics instead of weak free-text parsing.

**Tech Stack:** Vue 3 + TypeScript + Element Plus + Pinia, Java + Spring Boot 3, FastAPI + Pydantic + Python 3.9+, Vitest, JUnit 5, pytest

---

### Task 1: Lock the Inline AI UX with Failing Front-End Tests

**Files:**
- Modify: `triflow-web/apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workflow.test.ts`

**Step 1: Write the failing test**

Add assertions for:

- `roles` and `clues` AI panels open next to the clicked button, not as a detached block.
- workbench nav no longer exposes `ai-assist`.
- overview quick actions no longer link to standalone `ai-assist`.

Example assertions:

```ts
expect(wrapper.find('[data-testid="creator-workbench-item-ai-assist"]').exists()).toBe(false);
expect(wrapper.get('[data-testid="role-ai-inline-panel-0"]').isVisible()).toBe(true);
expect(wrapper.get('[data-testid="clue-ai-inline-panel-0"]').isVisible()).toBe(true);
```

**Step 2: Run test to verify it fails**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `FAIL`
- missing inline selectors or stale `ai-assist` entry

**Step 3: Implement the minimal UI change**

Do not touch back-end contracts in this task.

**Step 4: Re-run the tests**

Run the same command again.

Expected:
- `PASS`

---

### Task 2: Extract a Shared Inline AI Tool Component and Parser Helpers

**Files:**
- Create: `triflow-web/apps/web-admin/src/views/larp/creator/components/creator-ai-inline-panel.vue`
- Create: `triflow-web/apps/web-admin/src/views/larp/creator/creator-ai-parser.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/script-create/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-roles/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-clues/index.vue`

**Step 1: Move duplicated AI panel chrome into one component**

The shared component should own:

- visible / hidden state rendering
- near-button placement
- lightweight expand/collapse transition
- instruction textarea
- loading / empty / error / candidate list states
- action slots for candidate rendering and adopt buttons

The component API should stay minimal:

```ts
interface CreatorAiInlinePanelProps {
  loading: boolean;
  title: string;
  visible: boolean;
  errorMessage?: string;
  instruction: string;
}
```

**Step 2: Move duplicated parsing helpers into `creator-ai-parser.ts`**

Centralize:

- `cleanAiFieldValue`
- `extractAiField`
- list parsing helpers

This removes drift between `script-create`, `roles`, and `clues`.

**Step 3: Update the three pages to use the shared component**

Required behavior:

- `roles` and `clues` panels render immediately under the clicked button cluster
- `script-create` keeps the same candidate-only semantics
- no page auto-saves after AI adoption

**Step 4: Re-run front-end tests**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `PASS`

---

### Task 3: Downshift the Standalone `ai-assist` Page out of the Main Flow

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workflow.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/creator-workbench-layout.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-overview/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-ai-assist/index.vue`

**Step 1: Remove `ai-assist` from primary workbench action generation**

Do not expose it in:

- left nav
- overview quick actions
- overview next-step CTA

**Step 2: Keep the page only as a degraded fallback/debug entry**

The page may remain routable, but the copy must explicitly say:

- this is not the main creator path
- preferred entry points are `主档 / 角色 / 剧情 / 线索` inline tools

**Step 3: Add regression assertions**

Example:

```ts
expect(buildCreatorWorkflowActions('1001').map((item) => item.key)).not.toContain('ai-assist');
```

**Step 4: Re-run front-end tests**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts
```

Expected:
- `PASS`

---

### Task 4: Freeze the Plot Merge Rules with Failing Tests Before Reworking AI

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/plot-editor.test.ts`
- Create: `triflow-web/apps/web-admin/src/views/larp/creator/plot-ai-merge.test.ts`
- Create: `triflow-web/apps/web-admin/src/views/larp/creator/plot-ai-merge.ts`

**Step 1: Define merge modes in tests first**

The plot merge layer must support:

- `append`
- `insert_after`
- `rewrite_selected`

Required tests:

- appending new AI nodes keeps existing nodes and branches intact
- inserting after a selected node only touches the intended segment
- rewriting a selected segment leaves unrelated nodes unchanged
- unsupported node types normalize to legal internal enums

Example test shape:

```ts
expect(result.nodes.map((item) => item.nodeId)).toEqual(['node-1', 'node-2', 'node-3']);
expect(result.branches.some((item) => item.fromNodeId === 'node-1' && item.toNodeId === 'node-2')).toBe(true);
```

**Step 2: Run the new tests to verify failure**

Run:

```powershell
pnpm vitest run apps/web-admin/src/views/larp/creator/plot-editor.test.ts apps/web-admin/src/views/larp/creator/plot-ai-merge.test.ts
```

Expected:
- `FAIL`
- missing merge module or unsupported operation modes

**Step 3: Implement `plot-ai-merge.ts`**

Keep this file pure and framework-free. It should accept:

```ts
interface PlotAiCandidatePayload {
  operationMode: 'append' | 'insert_after' | 'rewrite_selected';
  targetNodeId?: string;
  nodes: Array<{ nodeType: string; summary: string }>;
  branches: Array<{ fromIndex: number; toIndex: number; triggerRule: string }>;
}
```

And return normalized drafts compatible with `plot-editor.ts`.

**Step 4: Re-run the tests**

Expected:
- `PASS`

---

### Task 5: Add a Structured Plot AI Contract from Vue to Spring Boot

**Files:**
- Modify: `triflow-web/apps/web-admin/src/api/larp/types.ts`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-plot/index.vue`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/pojo/dto/CreatorAiAssistRequestDTO.java`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpCreatorServiceImpl.java`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/service/impl/LarpInternalAiServiceImpl.java`

**Step 1: Extend the creator AI request contract**

Add optional fields for plot-only structured use:

- `sceneContext`
- `existingPlotGraph`
- `operationMode`
- `targetNodeId`

Do not break existing `script-create / roles / clues` callers.

**Step 2: Make `version-plot` send structured context**

The request should include:

- current plot nodes and branches
- selected node id
- creator instruction
- explicit required output format

Prompt guidance must tell AI:

- current graph format
- allowed node types
- operation mode semantics
- do not rewrite untouched existing nodes

**Step 3: Keep front-end adoption candidate-only**

The page should:

- render returned structured candidates
- show Chinese labels for node types
- apply candidates through `plot-ai-merge.ts`
- not auto-save the graph

**Step 4: Add back-end guards**

`LarpCreatorServiceImpl` should validate:

- `scriptId`
- `scriptVersionId`
- `instruction`
- plot structured fields when `assistType` is plot-specific

Reject malformed requests before calling the AI service.

---

### Task 6: Make FastAPI Return Structured Plot Candidates with Python-Side Validation

**Files:**
- Modify: `triflow-ai-service/app/schemas/creator_assist.py`
- Modify: `triflow-ai-service/app/services/creator_assist_service.py`
- Modify: `triflow-ai-service/app/adapters/openai_compatible_adapter.py`
- Create: `triflow-ai-service/app/services/plot_candidate_parser.py`
- Modify: `triflow-ai-service/tests/test_ai_service_api.py`
- Modify: `triflow-ai-service/tests/test_model_config_and_adapter.py`

**Step 1: Expand the schema**

Keep legacy compatibility for `suggestions`, but add structured optional fields such as:

```python
class PlotCandidateNode(BaseModel):
    nodeType: str
    summary: str

class PlotCandidateBranch(BaseModel):
    fromIndex: int
    toIndex: int
    triggerRule: str
```

Response payload for plot AI should support:

- `operationMode`
- `nodes`
- `branches`
- `riskNotes`
- `suggestions` as compatibility text

**Step 2: Build a dedicated parser in Python**

`plot_candidate_parser.py` should:

- parse JSON if the model obeys the contract
- normalize Chinese or English node types to internal enums
- discard malformed branch references
- preserve append/insert intent
- downgrade to safe empty candidates instead of crashing

**Step 3: Tighten the prompt for plot generation**

Update `_build_creator_assist_prompt` so plot requests explicitly demand JSON only:

- list allowed node types
- describe exact input graph shape
- describe exact output JSON shape
- forbid rewriting untouched nodes unless `rewrite_selected`

**Step 4: Add API and adapter tests**

Required assertions:

- plot request returns structured fields
- malformed model output is normalized safely
- non-plot requests still return legacy `suggestions`

**Step 5: Run pytest**

Run:

```powershell
python -m pytest triflow-ai-service/tests/test_ai_service_api.py triflow-ai-service/tests/test_model_config_and_adapter.py -q
```

Expected:
- `PASS`

---

### Task 7: Integrate Structured Plot Candidates Back into the Creator UI

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/version-plot/index.vue`
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/plot-ai-merge.ts`
- Modify: `triflow-web/apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts`

**Step 1: Render structured plot candidates**

Show:

- operation mode
- candidate nodes with Chinese node type labels
- candidate branches
- risk notes

**Step 2: Apply candidates without damaging existing content**

Use only `plot-ai-merge.ts` for adoption. Do not mutate `nodes`/`branches` inline from raw response text.

**Step 3: Add explicit user guidance**

Before adoption, show:

- how many nodes will be added or rewritten
- which node segment is affected
- current graph is not auto-saved

**Step 4: Re-run front-end tests**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/plot-editor.test.ts apps/web-admin/src/views/larp/creator/plot-ai-merge.test.ts
```

Expected:
- `PASS`

---

### Task 8: Full Verification Batch

**Files:**
- No new files in this task

**Step 1: Front-end verification**

Run:

```powershell
pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts apps/web-admin/src/views/larp/creator/plot-editor.test.ts apps/web-admin/src/views/larp/creator/plot-ai-merge.test.ts
pnpm build:admin
```

Expected:
- all targeted tests `PASS`
- `build:admin` succeeds

**Step 2: Spring Boot verification**

Run:

```powershell
mvn -pl business/larp-business -am -DskipTests=false "-Dtest=LarpCreatorServiceMainFlowTest,LarpCreatorServicePersistenceTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

Expected:
- `BUILD SUCCESS`

**Step 3: FastAPI verification**

Run:

```powershell
python -m pytest triflow-ai-service/tests/test_ai_service_api.py triflow-ai-service/tests/test_model_config_and_adapter.py -q
```

Expected:
- `PASS`

**Step 4: Browser verification**

Use `jack / root`.

Check:

- `/creator/scripts/new` inline AI still works and does not auto-create
- `/creator/script-versions/{id}/roles` AI panel opens under the clicked button and adopts candidate-only
- `/creator/script-versions/{id}/clues` AI panel opens under the clicked button and adopts candidate-only
- `/creator/script-versions/{id}/plot` returns structured candidates, shows Chinese node types, and only changes the selected segment after adoption
- creator main flow no longer depends on `/creator/script-versions/{id}/ai-assist`

---

### Recommended Execution Order

1. Front-end regression tests for inline placement and nav cleanup
2. Shared inline panel + shared parser extraction
3. Standalone `ai-assist` downshift
4. Plot merge rules with failing tests first
5. Structured plot contract in Vue + Spring Boot
6. Python parser + FastAPI response upgrade
7. Plot UI integration and candidate adoption
8. Full verification

### Explicit Non-Goals for This Cycle

- Do not implement complete multimodal asset generation
- Do not implement advanced collaborative editing or realtime co-authoring
- Do not build a standalone asset workshop
- Do not build full 3D scene authoring
- Do not expand realtime voice as a default creator-side AI interaction mode
- Do not delete the standalone `ai-assist` route unless later review confirms no residual debug value

### Items Still Marked `待确认`

- Whether lightweight manual asset slots should enter the creator workbench after AI hardening
- Whether lightweight read-only 3D scene preview should be added after plot AI stabilizes
- Whether the standalone `ai-assist` page should later be fully removed instead of merely downgraded
