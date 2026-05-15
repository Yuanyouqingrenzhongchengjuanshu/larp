<script setup lang="ts">
import type { CreatorAiAssistResult } from '#/api/larp/types';

import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';

import {
  createAiAssistTask,
  getCreatorScriptDetail,
  getCreatorVersionWorkspace,
  saveVersionClues,
} from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorAiInlinePanel from '../components/creator-ai-inline-panel.vue';
import CreatorAiModelSelect from '../components/creator-ai-model-select.vue';
import { useCreatorAiModelSelection } from '../creator-ai-model-selection';
import { extractAiField } from '../creator-ai-parser';
import CreatorWorkbenchLayout from '../creator-workbench-layout.vue';

const route = useRoute();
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

interface ClueDraft {
  clueId: string;
  title: string;
  revealStageId: string;
  visibilityRule: string;
  verifyRule: string;
}

function createEmptyClue(): ClueDraft {
  return {
    clueId: '',
    title: '',
    revealStageId: '',
    visibilityRule: '',
    verifyRule: '',
  };
}

const clues = ref<ClueDraft[]>([createEmptyClue()]);

const saving = ref(false);
const errorMessage = ref('');
const successMessage = ref('');
const aiInstruction = ref('');
const aiGenerating = ref(false);
const aiErrorMessage = ref('');
const aiTargetIndex = ref<null | number>(null);

interface ClueCandidate {
  revealStageId: string;
  riskNotes: string[];
  title: string;
  verifyRule: string;
  visibilityRule: string;
}

const aiCandidates = ref<ClueCandidate[]>([]);

function parseClueCandidate(response: CreatorAiAssistResult): ClueCandidate {
  const suggestions = response.suggestions ?? [];
  const structuredPayload = response.structuredPayload ?? {};
  return {
    title:
      (typeof structuredPayload.title === 'string'
        ? structuredPayload.title.trim()
        : '') || extractAiField(suggestions, '线索标题'),
    revealStageId:
      (typeof structuredPayload.revealStageId === 'string'
        ? structuredPayload.revealStageId.trim()
        : '') || extractAiField(suggestions, '揭示阶段'),
    visibilityRule:
      (typeof structuredPayload.visibilityRule === 'string'
        ? structuredPayload.visibilityRule.trim()
        : '') || extractAiField(suggestions, '可见性规则'),
    verifyRule:
      (typeof structuredPayload.verifyRule === 'string'
        ? structuredPayload.verifyRule.trim()
        : '') || extractAiField(suggestions, '验证规则'),
    riskNotes: response.riskNotes ?? [],
  };
}

function addClue() {
  clues.value = [...clues.value, createEmptyClue()];
}

function openAiAssist(index: number) {
  aiTargetIndex.value = index;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
  successMessage.value = '';
}

function closeAiAssist() {
  aiTargetIndex.value = null;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
}

function handleAiInstructionUpdate(value: string) {
  aiInstruction.value = value;
}

function applyPersistedClues(
  definitions: Array<{
    clueId: string;
    revealStageId: string;
    title: string;
    verifyRule: string;
    visibilityRule: string;
  }>,
) {
  clues.value =
    definitions.length > 0
      ? definitions.map((clue) => ({
          clueId: clue.clueId,
          title: clue.title,
          revealStageId: clue.revealStageId,
          visibilityRule: clue.visibilityRule,
          verifyRule: clue.verifyRule,
        }))
      : [createEmptyClue()];
}

async function ensureCreatorScriptContext() {
  if (
    larpStore.currentContext.scriptId &&
    larpStore.creatorScriptDraft.title &&
    larpStore.creatorScriptDraft.theme &&
    larpStore.creatorScriptDraft.worldType
  ) {
    return;
  }

  const scriptId = larpStore.currentContext.scriptId;
  if (!scriptId) {
    throw new Error('当前版本尚未绑定剧本主档，请先返回总览页刷新后重试。');
  }

  const detail = await getCreatorScriptDetail(scriptId);
  larpStore.setCreatorScriptDraft({
    title: detail.title,
    theme: detail.theme,
    worldType: detail.worldType,
    summary: detail.summary ?? '',
  });
}

async function handleGenerateClueCandidate() {
  aiGenerating.value = true;
  aiErrorMessage.value = '';
  successMessage.value = '';

  try {
    await ensureCreatorScriptContext();
    const targetIndex = aiTargetIndex.value;
    if (targetIndex === null) {
      throw new Error('请先选择要补全的线索草稿。');
    }
    const targetClue = clues.value[targetIndex];
    if (!targetClue) {
      throw new Error('当前线索草稿不存在，请刷新页面后重试。');
    }
    if (!aiInstruction.value.trim()) {
      throw new Error('请先输入你想补充的线索方向。');
    }

    const response = await createAiAssistTask({
      scriptId: String(larpStore.currentContext.scriptId),
      scriptVersionId: versionId.value,
      assistType: 'REWRITE_SETTING',
      scene: 'CLUE_EDITOR',
      modelConfigId: getSelectedAiModelConfigId(),
      contextPayload: {
        currentClue: {
          title: targetClue.title,
          revealStageId: targetClue.revealStageId,
          visibilityRule: targetClue.visibilityRule,
          verifyRule: targetClue.verifyRule,
        },
      },
      worldType: larpStore.creatorScriptDraft.worldType.trim(),
      sourceText: [
        larpStore.creatorScriptDraft.summary,
        targetClue.title,
        targetClue.visibilityRule,
        targetClue.verifyRule,
      ]
        .filter(Boolean)
        .join('\n'),
      instruction: [
        '请围绕线索定义生成候选，不要输出完整剧情幕次或角色卡。',
        '请尽量按字段返回：线索标题、揭示阶段、可见性规则、验证规则。',
        aiInstruction.value.trim(),
      ].join('\n'),
      constraints: [
        `题材：${larpStore.creatorScriptDraft.theme.trim() || '待确认'}`,
        `世界观：${larpStore.creatorScriptDraft.worldType.trim() || '待确认'}`,
      ],
    });

    aiCandidates.value = [parseClueCandidate(response)];
  } catch (error) {
    aiErrorMessage.value =
      error instanceof Error
        ? error.message
        : '线索 AI 候选生成失败，请稍后重试。';
  } finally {
    aiGenerating.value = false;
  }
}

function adoptClueCandidate(index: number) {
  const targetIndex = aiTargetIndex.value;
  const candidate = aiCandidates.value[index];

  if (targetIndex === null || !candidate || !clues.value[targetIndex]) {
    return;
  }

  clues.value[targetIndex] = {
    ...clues.value[targetIndex],
    title: candidate.title,
    revealStageId: candidate.revealStageId,
    visibilityRule: candidate.visibilityRule,
    verifyRule: candidate.verifyRule,
  };
  successMessage.value = 'AI 候选已写入当前线索草稿';
  closeAiAssist();
}

async function loadPersistedClues() {
  errorMessage.value = '';
  larpStore.setPageStatus('creatorVersionClues', 'LOADING');

  try {
    const workspace = await getCreatorVersionWorkspace(versionId.value);
    larpStore.updateCurrentContext({
      scriptId: workspace.scriptId,
      versionId: workspace.versionId,
    });
    applyPersistedClues(workspace.clueDefinitions);
    larpStore.setPageStatus('creatorVersionClues', 'EDITING');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '线索定义加载失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionClues', 'ERROR');
  }
}

async function handleSave() {
  saving.value = true;
  errorMessage.value = '';
  successMessage.value = '';
  larpStore.setPageStatus('creatorVersionClues', 'SAVING');

  try {
    await saveVersionClues(versionId.value, {
      versionId: versionId.value,
      clues: clues.value.map((clue) => ({
        clueId: clue.clueId || undefined,
        title: clue.title.trim(),
        revealStageId: clue.revealStageId.trim(),
        visibilityRule: clue.visibilityRule.trim(),
        verifyRule: clue.verifyRule.trim() || undefined,
      })),
    });
    successMessage.value = '已保存';
    larpStore.setPageStatus('creatorVersionClues', 'READY');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '线索定义保存失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionClues', 'ERROR');
  } finally {
    saving.value = false;
  }
}

onMounted(async () => {
  larpStore.markVisited('creatorVersionClues');
  larpStore.updateCurrentContext({ versionId: versionId.value });
  await loadPersistedClues();
});
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="clues"
    section-label="创作工作台 / 线索定义"
    title="线索编辑页"
    :version-id="versionId"
    description="用最小线索集合支撑主链路演示，重点记录线索标题、揭示阶段与可见性规则。"
  >
    <template #header-actions>
      <button
        class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm"
        type="button"
        @click="addClue"
      >
        添加线索
      </button>
    </template>

    <CreatorAiModelSelect v-model="selectedAiModelConfigId" class="mb-6" />

    <section
      v-for="(clue, index) in clues"
      :key="`${index}-${clue.title}`"
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="mb-4 flex justify-end">
        <button
          :data-testid="`clue-ai-assist-${index}`"
          class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
          type="button"
          @click="openAiAssist(index)"
        >
          AI 补全此线索
        </button>
      </div>

      <CreatorAiInlinePanel
        :panel-test-id="`clue-ai-inline-panel-${index}`"
        title="AI 线索辅助"
        description="输入线索方向，先生成候选，再决定是否采纳到当前线索草稿。"
        :visible="aiTargetIndex === index"
        :instruction="aiInstruction"
        instruction-test-id="clue-ai-instruction"
        instruction-placeholder="例如：我需要一个能把旧案和当下夜宴联系起来的关键线索。"
        :loading="aiGenerating"
        generate-test-id="generate-clue-ai-candidate"
        generate-label="生成线索候选"
        :error-message="aiErrorMessage"
        @close="closeAiAssist"
        @generate="handleGenerateClueCandidate"
        @update:instruction="handleAiInstructionUpdate"
      >
        <article
          v-for="(candidate, candidateIndex) in aiCandidates"
          :key="`${candidateIndex}-${candidate.title}`"
          class="mt-4 rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div class="space-y-2">
              <h4 class="text-base font-medium">
                {{ candidate.title || '候选线索' }}
              </h4>
              <p class="text-sm text-[var(--el-text-color-secondary)]">
                {{ candidate.revealStageId || '待确认阶段' }}
              </p>
            </div>
            <button
              :data-testid="`adopt-clue-ai-candidate-${candidateIndex}`"
              class="larp-creator-btn-primary rounded-full px-4 py-2 text-sm font-medium"
              type="button"
              @click="adoptClueCandidate(candidateIndex)"
            >
              采纳到当前线索
            </button>
          </div>

          <dl class="mt-4 grid gap-4 md:grid-cols-2">
            <div class="space-y-2">
              <dt class="text-sm font-medium">可见性规则</dt>
              <dd
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.visibilityRule || '待确认' }}
              </dd>
            </div>
            <div class="space-y-2">
              <dt class="text-sm font-medium">验证规则</dt>
              <dd
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.verifyRule || '待确认' }}
              </dd>
            </div>
          </dl>

          <div
            v-if="candidate.riskNotes.length > 0"
            class="mt-4 rounded-2xl bg-[var(--el-color-warning-light-9)] p-4"
          >
            <h5 class="text-sm font-medium">风险提示</h5>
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

      <div class="grid gap-4 md:grid-cols-2">
        <label class="space-y-2">
          <span class="text-sm font-medium">线索标题</span>
          <input
            :data-testid="`clue-title-${index}`"
            v-model="clue.title"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="如：染血木牌"
            type="text"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">揭示阶段</span>
          <input
            :data-testid="`clue-stage-${index}`"
            v-model="clue.revealStageId"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="如：node-1"
            type="text"
          />
        </label>
      </div>

      <div class="mt-4 grid gap-4 md:grid-cols-2">
        <label class="space-y-2">
          <span class="text-sm font-medium">可见性规则</span>
          <textarea
            :data-testid="`clue-visibility-${index}`"
            v-model="clue.visibilityRule"
            class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="描述玩家在什么条件下可以看到该线索"
          ></textarea>
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">验证规则</span>
          <textarea
            :data-testid="`clue-verify-rule-${index}`"
            v-model="clue.verifyRule"
            class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="待确认时可留空"
          ></textarea>
        </label>
      </div>
    </section>

    <section class="larp-creator-note rounded-2xl p-5">
      <p v-if="successMessage" class="text-sm text-[var(--el-color-success)]">
        {{ successMessage }}
      </p>
      <p v-else-if="errorMessage" class="text-sm text-[var(--el-color-danger)]">
        {{ errorMessage }}
      </p>
      <!-- <p v-else class="text-sm text-[var(--el-text-color-secondary)]">
        本轮先保证关键线索可保存，复杂线索状态流转与多节点联动仍待确认。
      </p> -->
    </section>

    <div class="flex justify-end">
      <button
        data-testid="save-clues"
        :disabled="saving"
        class="larp-creator-btn-primary rounded-full px-6 py-3 text-sm font-medium disabled:opacity-60"
        type="button"
        @click="handleSave"
      >
        {{ saving ? '保存中...' : '保存线索定义' }}
      </button>
    </div>
  </CreatorWorkbenchLayout>
</template>
