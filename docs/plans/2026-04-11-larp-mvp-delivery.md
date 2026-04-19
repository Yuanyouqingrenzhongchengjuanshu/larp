# Larp MVP Delivery Implementation Plan

> **For Codex:** REQUIRED METHOD: Execute this plan with `Plan -> Build -> Review -> Test` loops, keeping each completed batch compilable and testable before moving on.

**Goal:** Deliver the documented MVP for the immersive Chinese-style larp platform so the creator flow, player flow, and admin governance flow all have a runnable, testable main path.

**Architecture:** Reuse the existing Spring Boot + FastAPI + Vue route structure and close gaps in documented main flows before expanding experience polish. Persist creator data in MySQL-first mode, keep API contracts aligned with frontend pages, and treat browser-reload recovery and workflow continuity as MVP requirements instead of optional polish.

**Tech Stack:** Vue 3, TypeScript, Vitest, Java 17, Spring Boot 3, Maven, MySQL 8.0, FastAPI, Docker/Kubernetes docs, python-docx for final docx delivery.

---

## Delivery Standard

- Only claim a batch complete after compile and targeted tests pass.
- MVP first:
  - Creator flow can create, edit, persist, reload, review, and submit.
  - Player flow can browse, view detail, create match ticket, enter opening, enter session, and settle.
  - Admin flow can review queue, review detail, inspect risks, and inspect session detail.
- UX optimization second:
  - Fix navigation dead ends.
  - Improve page hierarchy and workflow guidance.
  - Keep advanced interactions marked as `待确认` when not yet implemented.
- Final delivery must include docx summaries for each completed functional area.

## Task 1: Lock Current Creator Baseline

**Files:**
- Verify: `triflow-web/apps/web-admin/src/views/larp/creator/**`
- Verify: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/*`

**Steps:**
1. Re-run creator frontend unit tests.
2. Re-run creator backend service tests.
3. Record remaining creator MVP gaps discovered during review.

**Verification:**
- `pnpm test:unit apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts apps/web-admin/src/views/larp/creator/creator-workflow.test.ts apps/web-admin/src/views/larp/creator/plot-editor.test.ts`
- `mvn -pl business/larp-business -am -DskipTests=false "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=LarpCreatorServiceMainFlowTest,LarpCreatorServicePersistenceTest" test`

## Task 2: Close Remaining Creator MVP Gaps

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/creator/**`
- Modify: `triflow-web/apps/web-admin/src/api/larp/**`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/**`
- Modify: `triflow-server/business/larp-business/src/test/java/com/glowxq/triflow/business/larp/**`

**Steps:**
1. Review creator pages against `docs/larp/frontend_pages.md`.
2. Write a failing test for the next creator gap.
3. Implement the minimal fix.
4. Re-run the relevant creator tests.
5. Repeat until creator main path has no documented dead end and saved data survives refresh.

**Verification:**
- Run targeted Vitest tests for changed pages.
- Run targeted Maven tests for changed creator services/controllers.

## Task 3: Audit Player MVP Against Docs

**Files:**
- Review: `triflow-web/apps/web-admin/src/views/larp/player/**`
- Review: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/**`
- Review: `docs/larp/api_contract.md`
- Review: `docs/larp/frontend_pages.md`

**Steps:**
1. Compare player routes with documented main flow.
2. Identify which player pages are static/demo-only versus backed by real APIs.
3. Create a gap list ordered by main-path severity.
4. Start with the earliest blocking step in the player chain.

**Verification:**
- Add or run targeted page/unit/service tests per gap.

## Task 4: Implement Player MVP Main Path

**Files:**
- Modify: player pages, player APIs, player backend services/controllers/tests

**Steps:**
1. Write the failing test for the first missing player behavior.
2. Implement the minimal API or page fix.
3. Re-run targeted tests.
4. Continue in order:
   - lobby
   - script detail
   - matching
   - opening
   - session
   - settlement

**Verification:**
- Targeted Vitest for page behavior.
- Targeted Maven tests for service/controller behavior.

## Task 5: Audit And Implement Admin MVP Main Path

**Files:**
- Modify: `triflow-web/apps/web-admin/src/views/larp/admin/**`
- Modify: `triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/**`
- Modify: related tests

**Steps:**
1. Review queue/detail/risk/session pages against docs.
2. Write failing tests for the earliest broken governance path.
3. Implement minimal fixes and re-run targeted tests.

**Verification:**
- Targeted Vitest tests for admin pages.
- Targeted Maven tests for admin services/controllers.

## Task 6: Real Flow Verification

**Files:**
- Verify application behavior, do not widen code scope without a failing test or reproduction.

**Steps:**
1. Run local app(s) if environment supports it.
2. Walk creator flow end-to-end in browser.
3. Walk player flow end-to-end in browser.
4. Walk admin flow end-to-end in browser.
5. Convert discovered regressions into failing automated tests before fixing.

**Verification:**
- Browser walkthrough records.
- Repeat targeted unit/service tests after each fix.

## Task 7: Docx Functional Summaries

**Files:**
- Create: `output/doc/larp-creator-mvp-summary.docx`
- Create: `output/doc/larp-player-mvp-summary.docx`
- Create: `output/doc/larp-admin-mvp-summary.docx`
- Create: `output/doc/larp-overall-delivery-summary.docx`

**Steps:**
1. Extract completed design and implementation facts from code and tests.
2. Use `python-docx` to generate structured delivery docs.
3. Render and visually inspect if docx rendering tools are available.
4. Call out any remaining `待确认` items explicitly.

**Verification:**
- Files exist and open correctly.
- If rendering tools are available, inspect page images.

## Current Priority Order

1. Creator remaining MVP gaps
2. Player main-path audit and first blocking fix
3. Admin main-path audit and first blocking fix
4. Browser-level verification
5. Docx delivery artifacts
