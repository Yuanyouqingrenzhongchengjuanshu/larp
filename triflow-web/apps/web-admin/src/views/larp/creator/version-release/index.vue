<script setup lang="ts">
import type {
  CreatorAiAssistResult,
  CreatorScriptDetail,
  CreatorVersionWorkspaceVO,
} from '#/api/larp/creator';

import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import {
  createAiAssistTask,
  getCreatorScriptDetail,
  getCreatorVersionWorkspace,
  submitScriptRelease,
} from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorAiModelSelect from '../components/creator-ai-model-select.vue';
import { useCreatorAiModelSelection } from '../creator-ai-model-selection';
import CreatorWorkbenchLayout from '../creator-workbench-layout.vue';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();
const { getSelectedAiModelConfigId, selectedAiModelConfigId } =
  useCreatorAiModelSelection();

const versionId = computed(() =>
  String(
    route.params.versionId ??
      larpStore.currentContext.versionId ??
      larpStore.sampleRouteParams.versionId,
  ),
);

const releaseNote = ref('');
const enableMatching = ref(false);
const submitting = ref(false);
const releaseStatus = ref('待提交');
const reviewRequired = ref<boolean | null>(null);
const errorMessage = ref('');
const contextErrorMessage = ref('');
const contextLoading = ref(false);
const evaluating = ref(false);
const evaluationErrorMessage = ref('');
const releaseWorkspace = ref<CreatorVersionWorkspaceVO | null>(null);
const scriptDetail = ref<CreatorScriptDetail | null>(null);
const playabilityResult = ref<CreatorAiAssistResult | null>(null);

interface PlayabilityCheck {
  detail: string;
  fixSuggestion: string;
  id: string;
  label: string;
  status: string;
}

interface PlayabilityPayload {
  checks: PlayabilityCheck[];
  demoPath: string[];
  grade: string;
  missingSections: string[];
  recommendedNextActions: string[];
  score: null | number;
}

larpStore.markVisited('creatorVersionRelease');
larpStore.updateCurrentContext({ versionId: versionId.value });

function readRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : {};
}

function readString(value: unknown): string {
  return typeof value === 'string' ? value : '';
}

function readNumber(value: unknown): null | number {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

function readStringArray(value: unknown): string[] {
  return Array.isArray(value)
    ? value.map((item) => readString(item)).filter(Boolean)
    : [];
}

function normalizePlayabilityCheck(value: unknown): PlayabilityCheck {
  const record = readRecord(value);
  return {
    detail: readString(record.detail),
    fixSuggestion: readString(record.fixSuggestion),
    id: readString(record.id),
    label: readString(record.label),
    status: readString(record.status),
  };
}

function normalizePlayabilityPayload(value: unknown): PlayabilityPayload {
  const record = readRecord(value);
  return {
    checks: Array.isArray(record.checks)
      ? record.checks.map((item) => normalizePlayabilityCheck(item))
      : [],
    demoPath: readStringArray(record.demoPath),
    grade: readString(record.grade),
    missingSections: readStringArray(record.missingSections),
    recommendedNextActions: readStringArray(record.recommendedNextActions),
    score: readNumber(record.score),
  };
}

const playabilityPayload = computed(() =>
  normalizePlayabilityPayload(playabilityResult.value?.structuredPayload),
);

const resolvedScriptId = computed(() =>
  String(
    releaseWorkspace.value?.scriptId ??
      scriptDetail.value?.scriptId ??
      larpStore.currentContext.scriptId ??
      '',
  ),
);

const resolvedWorldType = computed(
  () => scriptDetail.value?.worldType || '待确认',
);
const releaseContextReady = computed(() =>
  Boolean(
    releaseWorkspace.value && scriptDetail.value && resolvedScriptId.value,
  ),
);
const canEvaluatePlayability = computed(
  () => !contextLoading.value && !evaluating.value && releaseContextReady.value,
);

async function loadReleaseContext() {
  contextErrorMessage.value = '';
  contextLoading.value = true;
  try {
    const workspace = await getCreatorVersionWorkspace(versionId.value);
    if (!workspace) {
      return;
    }
    releaseWorkspace.value = workspace;
    larpStore.updateCurrentContext({
      scriptId: String(workspace.scriptId),
      versionId: versionId.value,
    });

    const detail = await getCreatorScriptDetail(String(workspace.scriptId));
    if (detail) {
      scriptDetail.value = detail;
    }
  } catch (error) {
    releaseWorkspace.value = null;
    scriptDetail.value = null;
    contextErrorMessage.value =
      error instanceof Error
        ? error.message
        : '版本上下文加载失败，可直接提交，但暂不能做 AI 评估。';
  } finally {
    contextLoading.value = false;
  }
}

async function handleSubmit() {
  submitting.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('creatorVersionRelease', 'SUBMITTING');

  try {
    const result = await submitScriptRelease(versionId.value, {
      versionId: versionId.value,
      releaseNote: releaseNote.value.trim() || undefined,
      enableMatching: enableMatching.value,
    });
    releaseStatus.value = result.releaseStatus;
    reviewRequired.value = result.reviewRequired;
    larpStore.setPageStatus('creatorVersionRelease', 'PENDING_REVIEW');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '发布申请提交失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionRelease', 'ERROR');
  } finally {
    submitting.value = false;
  }
}

async function handleEvaluatePlayability() {
  evaluating.value = true;
  evaluationErrorMessage.value = '';
  playabilityResult.value = null;

  try {
    if (!releaseWorkspace.value) {
      await loadReleaseContext();
    }
    if (!releaseContextReady.value) {
      throw new Error(
        '缺少剧本主档或版本工作区信息，无法进行发布前可玩性评估。',
      );
    }
    playabilityResult.value = await createAiAssistTask({
      scriptId: resolvedScriptId.value,
      scriptVersionId: versionId.value,
      assistType: 'PLAYABILITY_EVALUATION',
      scene: 'PLAYABILITY_EVALUATION',
      modelConfigId: getSelectedAiModelConfigId(),
      contextPayload: {
        releaseIntent: {
          enableMatching: enableMatching.value,
          releaseNote: releaseNote.value.trim(),
        },
        script: scriptDetail.value,
        workspace: releaseWorkspace.value,
      },
      worldType: resolvedWorldType.value,
      instruction:
        '请基于当前版本内容评估提交前可玩性，指出缺口、可演示路径和优先修复建议。',
      constraints: [
        '只输出候选评估，不自动覆盖创作者内容',
        '评估必须关联人数、角色、NPC、线索、分支、终局和玩家游玩路径',
        '允许创作者评估后继续调整，也允许直接提交发布申请',
      ],
    });
  } catch (error) {
    evaluationErrorMessage.value =
      error instanceof Error
        ? error.message
        : 'AI 可玩性评估失败，请稍后重试。';
  } finally {
    evaluating.value = false;
  }
}

function goToCreatorStep(step: 'clues' | 'plot' | 'roles') {
  router.push(`/creator/script-versions/${versionId.value}/${step}`);
}

onMounted(() => {
  void loadReleaseContext();
});
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="release"
    section-label="创作工作台 / 发布申请"
    title="发布页"
    :version-id="versionId"
    description="本轮只支撑 MVP 主链路演示稿提交，是否开放真实匹配仍以审核结果和后续确认项为准。"
    boundary-note="发布会影响版本状态流转，但本轮只补工作台导航与申请入口，不调整强制上架、强制匹配或删除等高风险语义。"
  >
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="grid gap-4 md:grid-cols-2">
        <article class="rounded-2xl bg-[var(--el-fill-color-light)] p-5">
          <p class="text-sm text-[var(--el-text-color-secondary)]">当前版本</p>
          <p class="mt-2 text-lg font-medium">{{ versionId }}</p>
        </article>
        <article class="rounded-2xl bg-[var(--el-fill-color-light)] p-5">
          <p class="text-sm text-[var(--el-text-color-secondary)]">提交状态</p>
          <p class="mt-2 text-lg font-medium">{{ releaseStatus }}</p>
        </article>
      </div>

      <label class="mt-6 block space-y-2">
        <span class="text-sm font-medium">发布说明</span>
        <textarea
          data-testid="release-note"
          v-model="releaseNote"
          class="min-h-32 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="说明本版本已完成的主链路范围与待确认项"
        ></textarea>
      </label>

      <label class="mt-4 block space-y-2">
        <span class="text-sm font-medium">是否申请进入可匹配状态</span>
        <select
          data-testid="enable-matching"
          v-model="enableMatching"
          class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
        >
          <option :value="false">否，仅提交审核</option>
          <option :value="true">是，审核通过后可进入匹配</option>
        </select>
      </label>
    </section>

    <section
      data-testid="playability-evaluation-panel"
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p class="text-sm text-[var(--el-text-color-secondary)]">
            提交前检查
          </p>
          <h2 class="mt-1 text-xl font-semibold">AI 可玩性评估</h2>
          <p
            class="mt-2 max-w-3xl text-sm leading-6 text-[var(--el-text-color-secondary)]"
          >
            评估会读取当前版本的主档、角色、剧情、分支和线索，只给出候选建议，不会自动覆盖内容。你可以先评估再调整，也可以直接提交发布申请。
          </p>
        </div>
        <button
          data-testid="evaluate-playability"
          :disabled="!canEvaluatePlayability"
          class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm font-medium disabled:opacity-60"
          type="button"
          @click="handleEvaluatePlayability"
        >
          {{
            evaluating
              ? '评估中...'
              : contextLoading
                ? '加载版本中...'
                : '先做 AI 评估'
          }}
        </button>
      </div>

      <CreatorAiModelSelect v-model="selectedAiModelConfigId" class="mt-5" />

      <p
        v-if="contextErrorMessage"
        class="mt-4 text-sm text-[var(--el-color-warning)]"
      >
        {{ contextErrorMessage }}
      </p>
      <p
        v-if="evaluationErrorMessage"
        class="mt-4 text-sm text-[var(--el-color-danger)]"
      >
        {{ evaluationErrorMessage }}
      </p>

      <div
        v-if="playabilityResult"
        data-testid="playability-result"
        class="mt-5 space-y-4"
      >
        <div class="grid gap-4 md:grid-cols-3">
          <article class="rounded-2xl bg-[var(--el-fill-color-light)] p-4">
            <p class="text-xs text-[var(--el-text-color-secondary)]">评分</p>
            <p class="mt-2 text-2xl font-semibold">
              {{
                playabilityPayload.score === null
                  ? '待确认'
                  : `${playabilityPayload.score}/100`
              }}
            </p>
          </article>
          <article class="rounded-2xl bg-[var(--el-fill-color-light)] p-4">
            <p class="text-xs text-[var(--el-text-color-secondary)]">等级</p>
            <p class="mt-2 text-2xl font-semibold">
              {{ playabilityPayload.grade || '待确认' }}
            </p>
          </article>
          <article class="rounded-2xl bg-[var(--el-fill-color-light)] p-4">
            <p class="text-xs text-[var(--el-text-color-secondary)]">风险</p>
            <p class="mt-2 text-2xl font-semibold">
              {{ playabilityResult.riskFlag || '待确认' }}
            </p>
          </article>
        </div>

        <div
          v-if="playabilityPayload.missingSections.length > 0"
          class="rounded-2xl bg-[var(--el-color-warning-light-9)] p-4"
        >
          <p class="text-sm font-medium">优先缺口</p>
          <p class="mt-2 text-sm leading-6">
            {{ playabilityPayload.missingSections.join('；') }}
          </p>
        </div>

        <div
          v-if="playabilityPayload.checks.length > 0"
          class="grid gap-3 md:grid-cols-2"
        >
          <article
            v-for="check in playabilityPayload.checks"
            :key="check.id || check.label"
            class="rounded-2xl border border-[var(--el-border-color)] p-4"
          >
            <div class="flex items-center justify-between gap-3">
              <p class="font-medium">{{ check.label }}</p>
              <span
                class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1 text-xs"
              >
                {{ check.status }}
              </span>
            </div>
            <p
              class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
            >
              {{ check.detail }}
            </p>
            <p v-if="check.fixSuggestion" class="mt-2 text-sm leading-6">
              {{ check.fixSuggestion }}
            </p>
          </article>
        </div>

        <div
          v-if="playabilityPayload.recommendedNextActions.length > 0"
          class="rounded-2xl bg-[var(--el-fill-color-light)] p-4"
        >
          <p class="text-sm font-medium">建议下一步</p>
          <p class="mt-2 text-sm leading-6">
            {{ playabilityPayload.recommendedNextActions.join('；') }}
          </p>
        </div>

        <div class="flex flex-wrap gap-3">
          <button
            data-testid="adjust-roles-after-evaluation"
            class="rounded-full border border-[var(--el-border-color)] px-4 py-2 text-sm"
            type="button"
            @click="goToCreatorStep('roles')"
          >
            去调整角色
          </button>
          <button
            data-testid="adjust-plot-after-evaluation"
            class="rounded-full border border-[var(--el-border-color)] px-4 py-2 text-sm"
            type="button"
            @click="goToCreatorStep('plot')"
          >
            去调整剧情
          </button>
          <button
            data-testid="adjust-clues-after-evaluation"
            class="rounded-full border border-[var(--el-border-color)] px-4 py-2 text-sm"
            type="button"
            @click="goToCreatorStep('clues')"
          >
            去调整线索
          </button>
        </div>
      </div>
    </section>

    <section class="larp-creator-note rounded-2xl p-5">
      <p v-if="errorMessage" class="text-sm text-[var(--el-color-danger)]">
        {{ errorMessage }}
      </p>
      <template v-else>
        <!-- <p class="text-sm text-[var(--el-text-color-secondary)]">
          高风险说明：发布会影响版本状态流转，但本轮只做申请提交，不做强制上架、强制匹配或删除操作。
        </p> -->
        <p
          v-if="reviewRequired !== null"
          class="mt-2 text-sm text-[var(--el-text-color-secondary)]"
        >
          审核要求：{{ reviewRequired ? '需要审核' : '待确认' }}
        </p>
      </template>
    </section>

    <div class="flex justify-end">
      <button
        data-testid="submit-release"
        :disabled="submitting"
        class="larp-creator-btn-accent rounded-full px-6 py-3 text-sm font-medium disabled:opacity-60"
        type="button"
        @click="handleSubmit"
      >
        {{ submitting ? '提交中...' : '提交发布申请' }}
      </button>
    </div>
  </CreatorWorkbenchLayout>
</template>
