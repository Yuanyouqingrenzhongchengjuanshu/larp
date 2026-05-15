<script setup lang="ts">
import type { CreatorAiAssistResult } from '#/api/larp/types';

import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { createAiAssistTask, createCreatorScript } from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorAiInlinePanel from '../components/creator-ai-inline-panel.vue';
import CreatorAiModelSelect from '../components/creator-ai-model-select.vue';
import { useCreatorAiModelSelection } from '../creator-ai-model-selection';
import { extractAiField } from '../creator-ai-parser';
import { getCreatorCreatedRoute } from '../creator-workflow';

import '../creator-theme.css';

const router = useRouter();
const larpStore = useLarpStore();
const { getSelectedAiModelConfigId, selectedAiModelConfigId } =
  useCreatorAiModelSelection();

const form = reactive({
  title: larpStore.creatorScriptDraft.title,
  theme: larpStore.creatorScriptDraft.theme,
  worldType: larpStore.creatorScriptDraft.worldType,
  summary: larpStore.creatorScriptDraft.summary,
  playerCountMin: larpStore.creatorScriptDraft.playerCountMin,
  playerCountMax: larpStore.creatorScriptDraft.playerCountMax,
  expectedDurationMinutes: larpStore.creatorScriptDraft.expectedDurationMinutes,
});

const submitting = ref(false);
const errorMessage = ref('');
const successMessage = ref('');
const aiInstruction = ref('');
const aiGenerating = ref(false);
const aiErrorMessage = ref('');
const aiPanelVisible = ref(false);
const fieldErrors = reactive({
  expectedDurationMinutes: '',
  playerCount: '',
  theme: '',
  title: '',
  worldType: '',
});

interface ScriptCreateCandidate {
  expectedDurationMinutes?: number;
  playerCountMax?: number;
  playerCountMin?: number;
  riskNotes: string[];
  summary: string;
  theme: string;
  title: string;
  worldType: string;
}

const aiCandidates = ref<ScriptCreateCandidate[]>([]);

larpStore.markVisited('creatorScriptCreate');
larpStore.setPageStatus('creatorScriptCreate', 'INIT');

function resetFieldErrors() {
  fieldErrors.expectedDurationMinutes = '';
  fieldErrors.playerCount = '';
  fieldErrors.theme = '';
  fieldErrors.title = '';
  fieldErrors.worldType = '';
}

function parsePositiveInteger(value: string) {
  const parsed = Number.parseInt(value, 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : undefined;
}

function readStructuredString(payload: Record<string, unknown>, key: string) {
  const value = payload[key];
  return typeof value === 'string' ? value.trim() : '';
}

function readStructuredPositiveInteger(
  payload: Record<string, unknown>,
  key: string,
) {
  const value = payload[key];
  if (typeof value === 'number' && Number.isFinite(value) && value > 0) {
    return value;
  }
  if (typeof value === 'string') {
    return parsePositiveInteger(value);
  }
  return undefined;
}

function parseScriptCreateCandidate(
  response: CreatorAiAssistResult,
): ScriptCreateCandidate {
  const suggestions = response.suggestions ?? [];
  const structuredPayload = response.structuredPayload ?? {};
  return {
    title:
      readStructuredString(structuredPayload, 'title') ||
      extractAiField(suggestions, ['标题建议', '剧本标题']),
    theme:
      readStructuredString(structuredPayload, 'theme') ||
      extractAiField(suggestions, ['题材建议', '题材']),
    worldType:
      readStructuredString(structuredPayload, 'worldType') ||
      extractAiField(suggestions, ['世界观建议', '世界观']),
    summary:
      readStructuredString(structuredPayload, 'summary') ||
      extractAiField(suggestions, ['摘要建议', '剧本摘要']),
    playerCountMin:
      readStructuredPositiveInteger(structuredPayload, 'playerCountMin') ??
      parsePositiveInteger(
        extractAiField(suggestions, ['最少人数建议', '最少人数']),
      ),
    playerCountMax:
      readStructuredPositiveInteger(structuredPayload, 'playerCountMax') ??
      parsePositiveInteger(
        extractAiField(suggestions, ['最多人数建议', '最多人数']),
      ),
    expectedDurationMinutes:
      readStructuredPositiveInteger(
        structuredPayload,
        'expectedDurationMinutes',
      ) ??
      parsePositiveInteger(extractAiField(suggestions, ['时长建议', '时长'])),
    riskNotes: response.riskNotes ?? [],
  };
}

function openAiAssist() {
  aiPanelVisible.value = true;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
  successMessage.value = '';
}

function closeAiAssist() {
  aiPanelVisible.value = false;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
}

function handleAiInstructionUpdate(value: string) {
  aiInstruction.value = value;
}

function validateCreateForm() {
  resetFieldErrors();

  const title = form.title.trim();
  const theme = form.theme.trim();
  const worldType = form.worldType.trim();
  const playerCountMin = Number(form.playerCountMin);
  const playerCountMax = Number(form.playerCountMax);
  const expectedDurationMinutes = Number(form.expectedDurationMinutes);
  let isValid = true;

  if (!title) {
    fieldErrors.title = '请填写剧本标题';
    isValid = false;
  }
  if (!theme) {
    fieldErrors.theme = '请填写题材标签';
    isValid = false;
  }
  if (!worldType) {
    fieldErrors.worldType = '请填写世界观';
    isValid = false;
  }
  if (
    !Number.isFinite(playerCountMin) ||
    !Number.isFinite(playerCountMax) ||
    playerCountMin < 1 ||
    playerCountMax < 1
  ) {
    fieldErrors.playerCount = '请填写有效的玩家人数范围';
    isValid = false;
  } else if (playerCountMax < playerCountMin) {
    fieldErrors.playerCount = '最多人数不能小于最少人数';
    isValid = false;
  }
  if (
    !Number.isFinite(expectedDurationMinutes) ||
    expectedDurationMinutes < 30
  ) {
    fieldErrors.expectedDurationMinutes = '请填写有效的体验时长';
    isValid = false;
  }

  return isValid;
}

async function handleGenerateAiCandidate() {
  aiGenerating.value = true;
  aiErrorMessage.value = '';
  successMessage.value = '';

  try {
    if (!aiInstruction.value.trim()) {
      throw new Error('请先输入你对剧本主档的模糊想法。');
    }

    const response = await createAiAssistTask({
      assistType: 'REWRITE_SETTING',
      scene: 'SCRIPT_CREATE',
      modelConfigId: getSelectedAiModelConfigId(),
      contextPayload: {
        currentDraft: {
          title: form.title.trim(),
          theme: form.theme.trim(),
          worldType: form.worldType.trim(),
          summary: form.summary.trim(),
          playerCountMin: Number(form.playerCountMin),
          playerCountMax: Number(form.playerCountMax),
          expectedDurationMinutes: Number(form.expectedDurationMinutes),
        },
      },
      worldType: form.worldType.trim() || '待确认',
      sourceText: [form.title.trim(), form.theme.trim(), form.summary.trim()]
        .filter(Boolean)
        .join('\n'),
      instruction: [
        '请围绕剧本主档输入页生成候选，不要输出角色卡、线索包或完整剧情幕次。',
        '请尽量按字段返回：标题建议、题材建议、世界观建议、摘要建议。',
        '如有把握，可补充：最少人数建议、最多人数建议、时长建议。',
        aiInstruction.value.trim(),
      ].join('\n'),
      constraints: [
        `当前题材：${form.theme.trim() || '待确认'}`,
        `当前世界观：${form.worldType.trim() || '待确认'}`,
      ],
    });

    aiCandidates.value = [parseScriptCreateCandidate(response)];
  } catch (error) {
    aiErrorMessage.value =
      error instanceof Error
        ? error.message
        : '主档 AI 候选生成失败，请稍后重试。';
  } finally {
    aiGenerating.value = false;
  }
}

function adoptAiCandidate(index: number) {
  const candidate = aiCandidates.value[index];
  if (!candidate) {
    return;
  }

  form.title = candidate.title || form.title;
  form.theme = candidate.theme || form.theme;
  form.worldType = candidate.worldType || form.worldType;
  form.summary = candidate.summary || form.summary;
  form.playerCountMin = candidate.playerCountMin ?? form.playerCountMin;
  form.playerCountMax = candidate.playerCountMax ?? form.playerCountMax;
  form.expectedDurationMinutes =
    candidate.expectedDurationMinutes ?? form.expectedDurationMinutes;
  larpStore.setCreatorScriptDraft({
    title: form.title,
    theme: form.theme,
    worldType: form.worldType,
    summary: form.summary,
    playerCountMin: Number(form.playerCountMin),
    playerCountMax: Number(form.playerCountMax),
    expectedDurationMinutes: Number(form.expectedDurationMinutes),
  });
  successMessage.value = 'AI 候选已写入当前主档草稿，尚未自动创建剧本';
  closeAiAssist();
}

async function handleCreate() {
  errorMessage.value = '';
  successMessage.value = '';
  if (!validateCreateForm()) {
    larpStore.setPageStatus('creatorScriptCreate', 'ERROR');
    return;
  }
  submitting.value = true;
  larpStore.setPageStatus('creatorScriptCreate', 'SUBMITTING');

  try {
    const payload = {
      title: form.title.trim(),
      theme: form.theme.trim(),
      worldType: form.worldType.trim(),
      summary: form.summary.trim(),
      playerCountMin: Number(form.playerCountMin),
      playerCountMax: Number(form.playerCountMax),
      expectedDurationMinutes: Number(form.expectedDurationMinutes),
    };
    const result = await createCreatorScript(payload);
    const scriptId = String(result.scriptId);
    const versionId = String(result.initialVersionId);

    larpStore.resetCreatorDraftFlow();
    larpStore.setCreatorScriptDraft(payload);
    larpStore.setCreatorIdentifiers({ scriptId, versionId });
    larpStore.updateCurrentContext({ scriptId, versionId });
    larpStore.setPageStatus('creatorScriptCreate', 'READY');

    await router.push(getCreatorCreatedRoute(scriptId, versionId));
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '创建失败，请稍后重试。';
    larpStore.setPageStatus('creatorScriptCreate', 'ERROR');
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <div class="larp-creator-shell mx-auto max-w-5xl space-y-6 p-6">
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="space-y-2">
          <p class="text-sm text-[var(--el-text-color-secondary)]">
            创作主链路第一步
          </p>
          <h1
            class="text-2xl font-semibold text-[var(--el-text-color-primary)]"
          >
            剧本设定输入
          </h1>
          <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
            先录入题材、世界观和基础设定。需要灵感时，直接在本页调用 AI
            生成主档候选；创建后进入版本工作台继续角色、剧情和线索编排。
          </p>
        </div>
        <button
          data-testid="script-create-ai-assist"
          class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
          type="button"
          @click="openAiAssist"
        >
          AI 辅助主档
        </button>
      </div>

      <CreatorAiModelSelect v-model="selectedAiModelConfigId" class="mt-5" />

      <div data-testid="script-create-ai-header-anchor">
        <CreatorAiInlinePanel
          panel-test-id="script-create-ai-inline-panel"
          title="AI 主档辅助"
          description="输入一个模糊想法，先生成剧本主档候选，再决定是否采纳到当前新建表单。"
          :visible="aiPanelVisible"
          :instruction="aiInstruction"
          instruction-test-id="script-create-ai-instruction"
          instruction-placeholder="例如：我想把这个剧本改得更偏宫廷权谋，并强化礼制与旧案冲突。"
          :loading="aiGenerating"
          generate-test-id="generate-script-create-ai-candidate"
          generate-label="生成主档候选"
          :error-message="aiErrorMessage"
          @close="closeAiAssist"
          @generate="handleGenerateAiCandidate"
          @update:instruction="handleAiInstructionUpdate"
        >
          <article
            v-for="(candidate, index) in aiCandidates"
            :key="`${index}-${candidate.title}`"
            class="mt-4 rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
          >
            <div class="flex flex-wrap items-start justify-between gap-3">
              <div class="space-y-2">
                <h3 class="text-base font-medium">
                  {{ candidate.title || '候选剧本主档' }}
                </h3>
                <p class="text-sm text-[var(--el-text-color-secondary)]">
                  {{ candidate.theme || '待确认' }} /
                  {{ candidate.worldType || '待确认' }}
                </p>
              </div>
              <button
                :data-testid="`adopt-script-create-ai-candidate-${index}`"
                class="larp-creator-btn-primary rounded-full px-4 py-2 text-sm font-medium"
                type="button"
                @click="adoptAiCandidate(index)"
              >
                采纳到当前表单
              </button>
            </div>

            <dl class="mt-4 grid gap-4 md:grid-cols-2">
              <div class="space-y-2">
                <dt class="text-sm font-medium">题材建议</dt>
                <dd
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  {{ candidate.theme || '待确认' }}
                </dd>
              </div>
              <div class="space-y-2">
                <dt class="text-sm font-medium">世界观建议</dt>
                <dd
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  {{ candidate.worldType || '待确认' }}
                </dd>
              </div>
              <div class="space-y-2">
                <dt class="text-sm font-medium">人数建议</dt>
                <dd
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  {{ candidate.playerCountMin ?? '待确认' }} -
                  {{ candidate.playerCountMax ?? '待确认' }}
                </dd>
              </div>
              <div class="space-y-2">
                <dt class="text-sm font-medium">时长建议</dt>
                <dd
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  {{ candidate.expectedDurationMinutes ?? '待确认' }}
                </dd>
              </div>
              <div class="space-y-2 md:col-span-2">
                <dt class="text-sm font-medium">摘要建议</dt>
                <dd
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  {{ candidate.summary || '待确认' }}
                </dd>
              </div>
            </dl>

            <div
              v-if="candidate.riskNotes.length > 0"
              class="mt-4 rounded-2xl bg-[var(--el-color-warning-light-9)] p-4"
            >
              <h4 class="text-sm font-medium">风险提示</h4>
              <ul
                class="mt-2 space-y-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                <li
                  v-for="(riskNote, riskIndex) in candidate.riskNotes"
                  :key="`${riskIndex}-${riskNote}`"
                >
                  {{ riskNote }}
                </li>
              </ul>
            </div>
          </article>
        </CreatorAiInlinePanel>
      </div>
    </section>

    <section
      class="grid gap-6 rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm lg:grid-cols-2"
    >
      <label class="space-y-2">
        <span class="text-sm font-medium">剧本标题</span>
        <input
          data-testid="script-title"
          v-model="form.title"
          class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="例如：锦衣夜宴"
          type="text"
        />
      </label>
      <p
        v-if="fieldErrors.title"
        class="larp-creator-field-error lg:col-span-2"
      >
        {{ fieldErrors.title }}
      </p>

      <label class="space-y-2">
        <span class="text-sm font-medium">题材标签</span>
        <input
          data-testid="script-theme"
          v-model="form.theme"
          class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="例如：宫廷疑案"
          type="text"
        />
      </label>
      <p
        v-if="fieldErrors.theme"
        class="larp-creator-field-error lg:col-span-2"
      >
        {{ fieldErrors.theme }}
      </p>

      <label class="space-y-2">
        <span class="text-sm font-medium">世界观</span>
        <input
          data-testid="script-world-type"
          v-model="form.worldType"
          class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="例如：架空古风"
          type="text"
        />
      </label>
      <p
        v-if="fieldErrors.worldType"
        class="larp-creator-field-error lg:col-span-2"
      >
        {{ fieldErrors.worldType }}
      </p>

      <div class="grid grid-cols-3 gap-4">
        <label class="space-y-2">
          <span class="text-sm font-medium">最少人数</span>
          <input
            data-testid="player-count-min"
            v-model.number="form.playerCountMin"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            min="1"
            type="number"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">最多人数</span>
          <input
            data-testid="player-count-max"
            v-model.number="form.playerCountMax"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            min="1"
            type="number"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">时长(分钟)</span>
          <input
            data-testid="expected-duration"
            v-model.number="form.expectedDurationMinutes"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            min="30"
            step="10"
            type="number"
          />
        </label>
      </div>
      <p
        v-if="fieldErrors.playerCount"
        class="larp-creator-field-error lg:col-span-2"
      >
        {{ fieldErrors.playerCount }}
      </p>
      <p
        v-if="fieldErrors.expectedDurationMinutes"
        class="larp-creator-field-error lg:col-span-2"
      >
        {{ fieldErrors.expectedDurationMinutes }}
      </p>

      <label class="space-y-2 lg:col-span-2">
        <span class="text-sm font-medium">故事设定</span>
        <textarea
          data-testid="script-summary"
          v-model="form.summary"
          class="min-h-40 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="描述核心矛盾、国风氛围、角色冲突和预期体验。"
        ></textarea>
      </label>
    </section>

    <section class="larp-creator-note rounded-2xl p-5">
      <h2 class="text-base font-medium">本轮改动范围</h2>
      <p class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]">
        本页仅负责剧本设定输入与主档创建。多模态素材生成、高级协同编辑本轮不做，如需扩展统一标记为“待确认”。
      </p>
      <p
        v-if="successMessage"
        class="mt-3 text-sm text-[var(--el-color-success)]"
      >
        {{ successMessage }}
      </p>
      <p v-if="errorMessage" class="mt-3 text-sm text-[var(--el-color-danger)]">
        {{ errorMessage }}
      </p>
    </section>

    <div class="flex justify-end">
      <button
        data-testid="create-script"
        :disabled="submitting"
        class="larp-creator-btn-primary rounded-full px-6 py-3 text-sm font-medium disabled:opacity-60"
        type="button"
        @click="handleCreate"
      >
        {{ submitting ? '创建中...' : '创建剧本主档' }}
      </button>
    </div>
  </div>
</template>
