<script setup lang="ts">
import type { PlotAiOperationMode } from '../plot-editor';

import { computed, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import {
  createAiAssistTask,
  getCreatorScriptDetail,
  getCreatorVersionWorkspace,
  savePlotGraph,
} from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorAiModelSelect from '../components/creator-ai-model-select.vue';
import { useCreatorAiModelSelection } from '../creator-ai-model-selection';
import CreatorWorkbenchLayout from '../creator-workbench-layout.vue';
import {
  addBranchDraft,
  addBranchFromNode,
  appendNode,
  ensureActiveNodeId,
  mergeAiCandidate,
  moveNode,
  normalizeNodes,
  PLOT_AI_OPERATION_MODES,
  removeNode,
} from '../plot-editor';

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

function createInitialNode() {
  return {
    nodeId: 'node-1',
    nodeType: 'OPENING',
    stageOrder: 1,
    summary: '',
  };
}

const nodes = ref(
  larpStore.creatorPlotDraft.nodes.length > 0
    ? normalizeNodes(
        larpStore.creatorPlotDraft.nodes.map((node) => ({ ...node })),
      )
    : [createInitialNode()],
);
const branches = ref(
  larpStore.creatorPlotDraft.branches.map((branch) => ({ ...branch })),
);
const activeNodeId = ref(
  ensureActiveNodeId(nodes.value, nodes.value[0]?.nodeId),
);
const saving = ref(false);
const saveMessage = ref(larpStore.creatorPlotDraft.lastSavedMessage);
const errorMessage = ref('');
const aiInstruction = ref('');
const aiGenerating = ref(false);
const aiErrorMessage = ref('');
const aiPanelVisible = ref(false);
const aiOperationMode = ref<PlotAiOperationMode>(
  normalizePlotOperationMode(
    larpStore.creatorPlotAssistPreferences.operationMode,
  ),
);
const selectedInsertAfterNodeId = ref('');

interface PlotCandidateNode {
  nodeType: string;
  summary: string;
}

interface PlotCandidate {
  branches: string[];
  nodes: PlotCandidateNode[];
  operationMode: PlotAiOperationMode;
  riskNotes: string[];
}

const aiCandidates = ref<PlotCandidate[]>([]);
const AI_OPERATION_MODE_OPTIONS: Array<{
  description: string;
  label: string;
  value: PlotAiOperationMode;
}> = [
  {
    description: '把候选节点追加到当前剧情末尾，不改已有主线。',
    label: '追加到末尾',
    value: 'append',
  },
  {
    description: '把候选节点插到当前选中节点之后，并把原后继节点顺延。',
    label: '插入当前节点后',
    value: 'insert_after',
  },
  {
    description: '只改写当前选中节点，必要时再把剩余候选接在后面。',
    label: '改写当前节点',
    value: 'rewrite_selected',
  },
];

const NODE_TYPE_OPTIONS = new Set([
  'CONFRONTATION',
  'ENDING',
  'INVESTIGATION',
  'OPENING',
  'TWIST',
]);

const NODE_TYPE_LABELS: Record<string, string> = {
  BRANCH: '调查',
  CONFRONTATION: '对峙',
  ENDING: '结局',
  INVESTIGATION: '调查',
  OPENING: '开场',
  TWIST: '反转',
};

const activeNode = computed(() =>
  nodes.value.find((node) => node.nodeId === activeNodeId.value),
);

const activeNodeBranches = computed(() =>
  branches.value.filter((branch) => branch.fromNodeId === activeNodeId.value),
);
const insertAfterTargetOptions = computed(() =>
  activeNodeBranches.value.map((branch) => ({
    description: branch.triggerRule || '待填写触发规则',
    label: `${branch.toNodeId} / ${branch.triggerRule || '待填写触发规则'}`,
    value: branch.toNodeId,
  })),
);
const requiresInsertAfterTarget = computed(
  () =>
    aiOperationMode.value === 'insert_after' &&
    insertAfterTargetOptions.value.length > 1,
);
const resolvedInsertAfterTargetNodeId = computed(() => {
  if (aiOperationMode.value !== 'insert_after') {
    return '';
  }

  if (
    insertAfterTargetOptions.value.some(
      (item) => item.value === selectedInsertAfterNodeId.value,
    )
  ) {
    return selectedInsertAfterNodeId.value;
  }

  return insertAfterTargetOptions.value.length === 1
    ? (insertAfterTargetOptions.value[0]?.value ?? '')
    : '';
});

function cleanAiFieldValue(value: string) {
  return value
    .replace(/^["'{\s]+/, '')
    .replace(/[}"'\s]+$/, '')
    .trim();
}

function extractAiField(suggestion: string, label: string) {
  if (!suggestion.includes(label)) {
    return '';
  }

  const separatorIndex = Math.max(
    suggestion.indexOf('：'),
    suggestion.indexOf(':'),
  );
  const rawValue =
    separatorIndex >= 0
      ? suggestion.slice(separatorIndex + 1)
      : suggestion.slice(suggestion.indexOf(label) + label.length);
  return cleanAiFieldValue(rawValue);
}

function normalizeCandidateNodeType(nodeType: string, index: number) {
  if (NODE_TYPE_OPTIONS.has(nodeType)) {
    return nodeType;
  }
  return index === 0 ? 'OPENING' : 'INVESTIGATION';
}

function getNodeTypeLabel(nodeType: string) {
  return NODE_TYPE_LABELS[nodeType] ?? nodeType;
}

function normalizePlotOperationMode(
  preferredMode?: string,
  fallbackMode: PlotAiOperationMode = 'append',
): PlotAiOperationMode {
  if (
    PLOT_AI_OPERATION_MODES.includes(
      String(preferredMode) as PlotAiOperationMode,
    )
  ) {
    return String(preferredMode) as PlotAiOperationMode;
  }
  return fallbackMode;
}

function getOperationModeLabel(operationMode: PlotAiOperationMode) {
  return (
    AI_OPERATION_MODE_OPTIONS.find((item) => item.value === operationMode)
      ?.label ?? '追加到末尾'
  );
}

function getPlotCandidateActionLabel(operationMode: PlotAiOperationMode) {
  if (operationMode === 'rewrite_selected') {
    return '改写当前节点草稿';
  }
  if (operationMode === 'insert_after') {
    return '插入当前节点后';
  }
  return '追加到剧情末尾';
}

function parsePlotCandidate(
  suggestions: string[],
  riskNotes: string[] = [],
  operationMode?: string,
  requestedMode: PlotAiOperationMode = 'append',
): PlotCandidate {
  const candidateNodes: PlotCandidateNode[] = [];
  const branchSuggestions: string[] = [];

  for (const suggestion of suggestions) {
    if (suggestion.includes('节点建议')) {
      candidateNodes.push({
        nodeType: 'INVESTIGATION',
        summary: extractAiField(suggestion, '节点建议'),
      });
      continue;
    }

    if (suggestion.includes('节点类型')) {
      const lastNode = candidateNodes.at(-1);
      if (lastNode) {
        lastNode.nodeType = normalizeCandidateNodeType(
          extractAiField(suggestion, '节点类型'),
          candidateNodes.length - 1,
        );
      }
      continue;
    }

    if (suggestion.includes('分支建议')) {
      const branch = extractAiField(suggestion, '分支建议');
      if (branch) {
        branchSuggestions.push(branch);
      }
    }
  }

  return {
    nodes: candidateNodes.filter((node) => node.summary),
    branches: branchSuggestions,
    operationMode: normalizePlotOperationMode(
      requestedMode,
      normalizePlotOperationMode(operationMode),
    ),
    riskNotes,
  };
}

function hasLocalDraft() {
  return (
    larpStore.creatorPlotDraft.versionId === versionId.value &&
    larpStore.creatorPlotDraft.nodes.length > 0
  );
}

function applyPlotDraft(
  plotNodes: Array<{
    nodeId: string;
    nodeType: string;
    stageOrder: number;
    summary: string;
  }>,
  plotBranches: Array<{
    branchId: string;
    fromNodeId: string;
    toNodeId: string;
    triggerRule: string;
  }>,
) {
  nodes.value =
    plotNodes.length > 0
      ? normalizeNodes(plotNodes.map((node) => ({ ...node })))
      : [createInitialNode()];
  branches.value = plotBranches.map((branch) => ({ ...branch }));
  activeNodeId.value = ensureActiveNodeId(nodes.value, nodes.value[0]?.nodeId);
  syncDraft();
}

function syncDraft() {
  nodes.value = normalizeNodes(nodes.value);
  activeNodeId.value = ensureActiveNodeId(nodes.value, activeNodeId.value);
  larpStore.setCreatorPlotDraft({
    versionId: versionId.value,
    nodes: nodes.value.map((node) => ({ ...node })),
    branches: branches.value.map((branch) => ({ ...branch })),
  });
}

function getNodeDisplaySummary(summary: string) {
  return summary || '待填写节点摘要';
}

function getOutgoingBranches(nodeId: string) {
  return branches.value.filter((branch) => branch.fromNodeId === nodeId);
}

function buildPlotAiContextPayload() {
  return {
    operationMode: aiOperationMode.value,
    activeNodeId: activeNodeId.value,
    targetNodeId: activeNodeId.value,
    insertAfterToNodeId: resolvedInsertAfterTargetNodeId.value || undefined,
    nodes: nodes.value.map((node) => ({
      nodeId: node.nodeId,
      nodeType: node.nodeType,
      stageOrder: node.stageOrder,
      summary: node.summary,
    })),
    branches: branches.value.map((branch) => ({
      branchId: branch.branchId,
      fromNodeId: branch.fromNodeId,
      toNodeId: branch.toNodeId,
      triggerRule: branch.triggerRule,
    })),
  };
}

function selectNode(nodeId: string) {
  activeNodeId.value = ensureActiveNodeId(nodes.value, nodeId);
}

function addNode() {
  const nextDraft = appendNode(nodes.value, branches.value);
  nodes.value = nextDraft.nodes;
  branches.value = nextDraft.branches;
  activeNodeId.value = ensureActiveNodeId(
    nodes.value,
    nextDraft.nodes.at(-1)?.nodeId,
  );
  syncDraft();
}

function handleMoveNode(nodeId: string, direction: 'down' | 'up') {
  const nextDraft = moveNode(nodes.value, branches.value, nodeId, direction);
  nodes.value = nextDraft.nodes;
  branches.value = nextDraft.branches;
  activeNodeId.value = ensureActiveNodeId(nodes.value, nodeId);
  syncDraft();
}

function handleRemoveNode(nodeId: string) {
  const nextDraft = removeNode(nodes.value, branches.value, nodeId);
  nodes.value =
    nextDraft.nodes.length > 0 ? nextDraft.nodes : [createInitialNode()];
  branches.value = nextDraft.branches;
  activeNodeId.value = ensureActiveNodeId(
    nodes.value,
    activeNodeId.value === nodeId ? undefined : activeNodeId.value,
  );
  syncDraft();
}

function handleAddBranch() {
  branches.value = addBranchDraft(nodes.value, branches.value);
  syncDraft();
}

function handleAddBranchFromActive() {
  branches.value = addBranchFromNode(
    nodes.value,
    branches.value,
    activeNodeId.value,
  );
  syncDraft();
}

function handleRemoveBranch(branchId: string) {
  branches.value = branches.value.filter((item) => item.branchId !== branchId);
  syncDraft();
}

function handleActiveNodeSummaryInput(event: Event) {
  const target = event.target as HTMLTextAreaElement | null;
  if (!target || !activeNode.value) {
    return;
  }

  activeNode.value.summary = target.value;
  syncDraft();
}

function handleActiveNodeTypeChange(event: Event) {
  const target = event.target as HTMLSelectElement | null;
  if (!target || !activeNode.value) {
    return;
  }

  activeNode.value.nodeType = target.value;
  syncDraft();
}

function openAiAssist() {
  aiPanelVisible.value = true;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
  saveMessage.value = '';
}

function closeAiAssist() {
  aiPanelVisible.value = false;
  aiInstruction.value = '';
  aiErrorMessage.value = '';
  aiCandidates.value = [];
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

async function handleGeneratePlotCandidate() {
  aiGenerating.value = true;
  aiErrorMessage.value = '';
  saveMessage.value = '';

  try {
    await ensureCreatorScriptContext();
    if (!aiInstruction.value.trim()) {
      throw new Error('请先输入你希望补充的剧情方向。');
    }
    if (
      requiresInsertAfterTarget.value &&
      !resolvedInsertAfterTargetNodeId.value
    ) {
      throw new Error('请选择要顺延的后继分支。');
    }

    const response = await createAiAssistTask({
      scriptId: String(larpStore.currentContext.scriptId),
      scriptVersionId: versionId.value,
      assistType: 'REWRITE_SETTING',
      scene: 'PLOT_EDITOR',
      modelConfigId: getSelectedAiModelConfigId(),
      contextPayload: buildPlotAiContextPayload(),
      worldType: larpStore.creatorScriptDraft.worldType.trim(),
      sourceText: [
        larpStore.creatorScriptDraft.summary,
        ...nodes.value.map((node) => node.summary).filter(Boolean),
      ].join('\n'),
      instruction: [
        '请围绕剧情编排生成候选，不要输出角色卡或线索包。',
        '请尽量按字段返回：节点建议、节点类型、分支建议。',
        `本次采纳方式：${aiOperationMode.value}`,
        aiInstruction.value.trim(),
      ].join('\n'),
      constraints: [
        `题材：${larpStore.creatorScriptDraft.theme.trim() || '待确认'}`,
        `世界观：${larpStore.creatorScriptDraft.worldType.trim() || '待确认'}`,
      ],
    });

    aiCandidates.value = [
      parsePlotCandidate(
        response.suggestions ?? [],
        response.riskNotes ?? [],
        response.operationMode,
        aiOperationMode.value,
      ),
    ];
  } catch (error) {
    aiErrorMessage.value =
      error instanceof Error
        ? error.message
        : '剧情 AI 候选生成失败，请稍后重试。';
  } finally {
    aiGenerating.value = false;
  }
}

function adoptPlotCandidate(index: number) {
  const candidate = aiCandidates.value[index];
  if (!candidate || candidate.nodes.length === 0) {
    return;
  }

  const previousActiveNodeId = activeNodeId.value;
  const mergedDraft = mergeAiCandidate(
    nodes.value.map((node) => ({ ...node })),
    branches.value.map((branch) => ({ ...branch })),
    {
      branches: candidate.branches,
      nodes: candidate.nodes.map((node) => ({
        nodeType: normalizeCandidateNodeType(node.nodeType, 0),
        summary: node.summary,
      })),
      operationMode: candidate.operationMode,
    },
    activeNodeId.value,
    resolvedInsertAfterTargetNodeId.value || undefined,
  );

  applyPlotDraft(mergedDraft.nodes, mergedDraft.branches);
  const operationMode = candidate.operationMode || 'append';
  const preferredSummary = candidate.nodes.at(-1)?.summary;
  const preferredActiveNodeId =
    operationMode === 'rewrite_selected'
      ? previousActiveNodeId
      : mergedDraft.nodes.findLast((node) => node.summary === preferredSummary)
          ?.nodeId || previousActiveNodeId;
  activeNodeId.value = ensureActiveNodeId(
    mergedDraft.nodes,
    preferredActiveNodeId,
  );
  if (operationMode === 'rewrite_selected') {
    saveMessage.value = 'AI 候选已改写当前节点草稿';
  } else if (operationMode === 'insert_after') {
    saveMessage.value = 'AI 候选已插入到当前节点后';
  } else {
    saveMessage.value = 'AI 候选已插入当前剧情草稿';
  }
  closeAiAssist();
}

async function loadPersistedPlotDraft() {
  errorMessage.value = '';
  larpStore.setPageStatus('creatorVersionPlot', 'LOADING');

  try {
    const workspace = await getCreatorVersionWorkspace(versionId.value);
    larpStore.updateCurrentContext({
      scriptId: workspace.scriptId,
      versionId: workspace.versionId,
    });
    applyPlotDraft(workspace.plotNodes, workspace.plotBranches);
    larpStore.setPageStatus('creatorVersionPlot', 'EDITING');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '剧情图加载失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionPlot', 'ERROR');
  }
}

async function handleSave() {
  errorMessage.value = '';
  saveMessage.value = '';
  saving.value = true;
  larpStore.setPageStatus('creatorVersionPlot', 'SAVING');

  const payload = {
    versionId: versionId.value,
    nodes: nodes.value.map((node) => ({ ...node })),
    branches: branches.value.map((branch) => ({ ...branch })),
  };

  try {
    await savePlotGraph(versionId.value, payload);
    larpStore.setCreatorPlotDraft(payload);
    larpStore.markCreatorPlotSaved('已保存');
    larpStore.setPageStatus('creatorVersionPlot', 'READY');
    saveMessage.value = '已保存';
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '保存失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionPlot', 'ERROR');
  } finally {
    saving.value = false;
  }
}

async function handleVerifySavedDraft() {
  await router.push(`/creator/script-versions/${versionId.value}/overview`);
}

onMounted(async () => {
  larpStore.markVisited('creatorVersionPlot');
  larpStore.setCreatorIdentifiers({ versionId: versionId.value });
  if (hasLocalDraft()) {
    larpStore.setPageStatus('creatorVersionPlot', 'EDITING');
    return;
  }
  await loadPersistedPlotDraft();
});

watch(aiOperationMode, (value) => {
  larpStore.setCreatorPlotAssistPreferences({
    operationMode: value,
  });
});

watch(
  [
    aiOperationMode,
    activeNodeId,
    () => insertAfterTargetOptions.value.map((item) => item.value).join('|'),
  ],
  () => {
    if (aiOperationMode.value !== 'insert_after') {
      selectedInsertAfterNodeId.value = '';
      return;
    }

    if (insertAfterTargetOptions.value.length === 1) {
      selectedInsertAfterNodeId.value =
        insertAfterTargetOptions.value[0]?.value ?? '';
      return;
    }

    if (
      !insertAfterTargetOptions.value.some(
        (item) => item.value === selectedInsertAfterNodeId.value,
      )
    ) {
      selectedInsertAfterNodeId.value = '';
    }
  },
  { immediate: true },
);
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="plot"
    section-label="创作工作台 / 剧情编排"
    title="可视化脚本编辑区"
    :version-id="versionId"
    description="当前页已切到“画布选节点、右侧编辑明细”的工作模式，先定幕次与关系，再补节点摘要和触发规则。"
  >
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="grid gap-6 xl:grid-cols-[1.45fr_0.95fr]">
        <article
          class="rounded-3xl border border-dashed border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-5"
        >
          <div class="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 class="text-lg font-medium">剧情节点画布</h2>
              <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                当前版本：{{
                  versionId
                }}。从左侧画布选择节点，再在右侧编辑表单中补全内容。
              </p>
            </div>
            <button
              data-testid="plot-ai-assist"
              class="larp-creator-btn-accent rounded-full px-4 py-2 text-sm font-medium"
              type="button"
              @click="openAiAssist"
            >
              AI 辅助剧情
            </button>
          </div>

          <section
            v-if="aiPanelVisible"
            class="mt-5 rounded-2xl border border-[var(--el-color-warning-light-5)] bg-white p-5 shadow-sm"
          >
            <div class="flex flex-wrap items-start justify-between gap-3">
              <div class="space-y-2">
                <h3 class="text-base font-medium">AI 剧情辅助</h3>
                <p
                  class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
                >
                  输入模糊剧情意图，先生成节点和分支候选，再决定是否插入当前剧情草稿。
                </p>
              </div>
              <button
                data-testid="close-plot-ai-panel"
                class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
                type="button"
                @click="closeAiAssist"
              >
                收起工具
              </button>
            </div>

            <CreatorAiModelSelect
              v-model="selectedAiModelConfigId"
              class="mt-4"
            />

            <label class="mt-4 block space-y-2">
              <span class="text-sm font-medium">采纳方式</span>
              <select
                data-testid="plot-ai-operation-mode"
                v-model="aiOperationMode"
                class="w-full rounded-2xl border border-[var(--el-border-color)] bg-white px-4 py-3 text-sm outline-none"
              >
                <option
                  v-for="option in AI_OPERATION_MODE_OPTIONS"
                  :key="option.value"
                  :value="option.value"
                >
                  {{ option.label }}
                </option>
              </select>
              <p
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{
                  AI_OPERATION_MODE_OPTIONS.find(
                    (item) => item.value === aiOperationMode,
                  )?.description
                }}
              </p>
            </label>

            <label
              v-if="
                aiOperationMode === 'insert_after' &&
                insertAfterTargetOptions.length > 1
              "
              class="mt-4 block space-y-2"
            >
              <span class="text-sm font-medium">顺延哪一条后继分支</span>
              <select
                data-testid="plot-ai-insert-target"
                v-model="selectedInsertAfterNodeId"
                class="w-full rounded-2xl border border-[var(--el-border-color)] bg-white px-4 py-3 text-sm outline-none"
              >
                <option value="">请选择要顺延的分支</option>
                <option
                  v-for="option in insertAfterTargetOptions"
                  :key="option.value"
                  :value="option.value"
                >
                  {{ option.label }}
                </option>
              </select>
              <p
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                当前节点存在多条后继分支。请选择本次插入后要被顺延的那一条，避免改动错误主线。
              </p>
            </label>

            <div
              v-else-if="aiOperationMode === 'insert_after'"
              class="mt-4 rounded-2xl bg-[var(--el-fill-color-lighter)] p-4 text-sm text-[var(--el-text-color-secondary)]"
            >
              <template v-if="insertAfterTargetOptions.length === 1">
                当前将自动顺延到：{{ insertAfterTargetOptions[0]?.label }}
              </template>
              <template v-else>
                当前节点没有显式后继分支，本次会直接在当前节点后插入候选，不改现有分支关系。
              </template>
            </div>

            <label class="mt-4 block space-y-2">
              <span class="text-sm font-medium">剧情想法</span>
              <textarea
                data-testid="plot-ai-instruction"
                v-model="aiInstruction"
                class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
                placeholder="例如：我想补一个从夜宴到旧案调查的过渡。"
              ></textarea>
            </label>

            <div class="mt-4 flex justify-end">
              <button
                data-testid="generate-plot-ai-candidate"
                :disabled="aiGenerating"
                class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium disabled:opacity-60"
                type="button"
                @click="handleGeneratePlotCandidate"
              >
                {{ aiGenerating ? '生成中...' : '生成剧情候选' }}
              </button>
            </div>

            <p
              v-if="aiErrorMessage"
              class="mt-4 text-sm text-[var(--el-color-danger)]"
            >
              {{ aiErrorMessage }}
            </p>

            <article
              v-for="(candidate, index) in aiCandidates"
              :key="`${index}-${candidate.nodes.length}`"
              class="mt-4 rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-5"
            >
              <div class="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <h4 class="text-base font-medium">候选剧情片段</h4>
                  <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                    共 {{ candidate.nodes.length }} 个节点候选
                  </p>
                  <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                    采纳方式：{{
                      getOperationModeLabel(candidate.operationMode)
                    }}
                  </p>
                </div>
                <button
                  :data-testid="`adopt-plot-ai-candidate-${index}`"
                  class="larp-creator-btn-primary rounded-full px-4 py-2 text-sm font-medium"
                  type="button"
                  @click="adoptPlotCandidate(index)"
                >
                  {{ getPlotCandidateActionLabel(candidate.operationMode) }}
                </button>
              </div>

              <div class="mt-4 space-y-3">
                <article
                  v-for="(node, nodeIndex) in candidate.nodes"
                  :key="`${nodeIndex}-${node.summary}`"
                  class="rounded-2xl bg-white p-4"
                >
                  <p
                    class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
                  >
                    {{ getNodeTypeLabel(node.nodeType) }}
                  </p>
                  <p
                    class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
                  >
                    {{ node.summary }}
                  </p>
                </article>
              </div>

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
          </section>

          <div
            data-testid="plot-canvas"
            class="mt-5 grid gap-4 md:grid-cols-2 2xl:grid-cols-3"
          >
            <button
              v-for="node in nodes"
              :key="node.nodeId"
              :data-testid="`plot-node-card-${node.nodeId}`"
              class="rounded-3xl border bg-white px-5 py-4 text-left shadow-sm transition"
              :class="[
                activeNodeId === node.nodeId
                  ? 'border-[#1f6a54] ring-2 ring-[#cfe6df]'
                  : 'border-[var(--el-border-color)] hover:border-[#7fb2a2]',
              ]"
              type="button"
              @click="selectNode(node.nodeId)"
            >
              <div class="flex items-start justify-between gap-3">
                <div>
                  <p
                    class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
                  >
                    第 {{ node.stageOrder }} 幕 /
                    {{ getNodeTypeLabel(node.nodeType) }}
                  </p>
                  <h3 class="mt-2 text-base font-medium">
                    {{ getNodeDisplaySummary(node.summary) }}
                  </h3>
                </div>
                <span
                  class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1 text-xs"
                >
                  {{ node.nodeId }}
                </span>
              </div>

              <div class="mt-4 flex flex-wrap gap-2">
                <span
                  v-for="branch in getOutgoingBranches(node.nodeId)"
                  :key="`card-branch-${branch.branchId}`"
                  class="rounded-full bg-[#eef6f3] px-3 py-1 text-xs text-[#1f6a54]"
                >
                  → {{ branch.toNodeId }}
                </span>
                <span
                  v-if="getOutgoingBranches(node.nodeId).length === 0"
                  class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1 text-xs text-[var(--el-text-color-secondary)]"
                >
                  待补分支
                </span>
              </div>
            </button>
          </div>

          <div class="mt-5 flex justify-center">
            <button
              class="larp-creator-btn-secondary rounded-full px-6 py-3 text-sm font-medium"
              type="button"
              @click="addNode"
            >
              在下方添加节点
            </button>
          </div>

          <div
            class="mt-5 rounded-2xl bg-white p-4 text-sm text-[var(--el-text-color-secondary)]"
          >
            画布用于确认剧情节点、幕次顺序和显式分支走向。主线顺序默认按幕次推进，分支关系由下方列表显式维护。
          </div>

          <div
            data-testid="plot-branch-list"
            class="mt-6 rounded-2xl border border-[var(--el-border-color)] bg-white p-5"
          >
            <div class="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 class="text-base font-medium">分支关系列表</h3>
                <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                  保留手动分支编辑，同时支持从当前选中节点一键补后续分支。
                </p>
              </div>
              <button
                class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
                type="button"
                @click="handleAddBranch"
              >
                添加分支
              </button>
            </div>

            <div v-if="branches.length > 0" class="mt-4 space-y-3">
              <article
                v-for="branch in branches"
                :key="branch.branchId"
                class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4"
              >
                <div class="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p class="font-medium">
                      {{ branch.fromNodeId }} → {{ branch.toNodeId }}
                    </p>
                    <p
                      class="mt-1 text-sm text-[var(--el-text-color-secondary)]"
                    >
                      {{ branch.triggerRule || '待填写触发规则' }}
                    </p>
                  </div>
                  <button
                    class="rounded-full border border-[var(--el-color-danger-light-5)] px-3 py-2 text-xs text-[var(--el-color-danger)]"
                    type="button"
                    @click="handleRemoveBranch(branch.branchId)"
                  >
                    删除分支
                  </button>
                </div>

                <div class="mt-3 grid gap-3 md:grid-cols-[1fr_1fr_1.3fr]">
                  <label class="space-y-2">
                    <span class="text-xs text-[var(--el-text-color-secondary)]">
                      起始节点
                    </span>
                    <select
                      v-model="branch.fromNodeId"
                      class="w-full rounded-xl border border-[var(--el-border-color)] px-3 py-2 outline-none"
                      @change="syncDraft"
                    >
                      <option
                        v-for="node in nodes"
                        :key="`from-${branch.branchId}-${node.nodeId}`"
                        :value="node.nodeId"
                      >
                        {{ node.nodeId }}
                      </option>
                    </select>
                  </label>
                  <label class="space-y-2">
                    <span class="text-xs text-[var(--el-text-color-secondary)]">
                      目标节点
                    </span>
                    <select
                      v-model="branch.toNodeId"
                      class="w-full rounded-xl border border-[var(--el-border-color)] px-3 py-2 outline-none"
                      @change="syncDraft"
                    >
                      <option
                        v-for="node in nodes"
                        :key="`to-${branch.branchId}-${node.nodeId}`"
                        :value="node.nodeId"
                      >
                        {{ node.nodeId }}
                      </option>
                    </select>
                  </label>
                  <label class="space-y-2">
                    <span class="text-xs text-[var(--el-text-color-secondary)]">
                      触发规则
                    </span>
                    <input
                      v-model="branch.triggerRule"
                      class="w-full rounded-xl border border-[var(--el-border-color)] px-3 py-2 outline-none"
                      placeholder="输入触发条件"
                      type="text"
                      @input="syncDraft"
                    />
                  </label>
                </div>
              </article>
            </div>
            <p
              v-else
              class="mt-4 text-sm text-[var(--el-text-color-secondary)]"
            >
              当前还没有显式分支，可先从画布中选中节点，再从右侧补一条后续分支。
            </p>
          </div>
        </article>

        <aside
          class="rounded-3xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
        >
          <div v-if="activeNode" class="space-y-6">
            <div>
              <p class="text-sm text-[var(--el-text-color-secondary)]">
                当前节点表单
              </p>
              <div
                class="mt-2 flex flex-wrap items-center justify-between gap-3"
              >
                <h2 data-testid="active-node-id" class="text-xl font-semibold">
                  {{ activeNode.nodeId }}
                </h2>
                <span
                  class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1 text-xs"
                >
                  第 {{ activeNode.stageOrder }} 幕
                </span>
              </div>
            </div>

            <label class="space-y-2">
              <span class="text-sm font-medium">节点类型</span>
              <select
                :value="activeNode.nodeType"
                class="w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
                @change="handleActiveNodeTypeChange"
              >
                <option
                  v-for="nodeType in NODE_TYPE_OPTIONS"
                  :key="nodeType"
                  :value="nodeType"
                >
                  {{ getNodeTypeLabel(nodeType) }}
                </option>
              </select>
            </label>

            <label class="space-y-2">
              <span class="text-sm font-medium">节点摘要</span>
              <textarea
                data-testid="active-node-summary"
                :value="activeNode.summary"
                class="min-h-40 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
                placeholder="输入当前节点的剧情摘要、舞台气氛和关键冲突"
                @input="handleActiveNodeSummaryInput"
              ></textarea>
            </label>

            <div class="rounded-2xl bg-[var(--el-fill-color-lighter)] p-4">
              <h3 class="text-sm font-medium">触发规则说明</h3>
              <p
                class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                当前节点的主线顺序由幕次决定，显式分支用于表达额外跳转条件。保存前请至少确认摘要与关键分支的触发描述可读。
              </p>
            </div>

            <div class="flex flex-wrap gap-2">
              <button
                class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
                type="button"
                @click="handleMoveNode(activeNode.nodeId, 'up')"
              >
                上移
              </button>
              <button
                class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
                type="button"
                @click="handleMoveNode(activeNode.nodeId, 'down')"
              >
                下移
              </button>
              <button
                data-testid="add-branch-from-active"
                class="larp-creator-btn-accent rounded-full px-4 py-2 text-sm"
                type="button"
                @click="handleAddBranchFromActive"
              >
                从当前节点新增分支
              </button>
              <button
                class="rounded-full border border-[var(--el-color-danger-light-5)] px-4 py-2 text-sm text-[var(--el-color-danger)]"
                type="button"
                @click="handleRemoveNode(activeNode.nodeId)"
              >
                删除节点
              </button>
            </div>

            <div>
              <p class="text-sm font-medium">当前节点的出边</p>
              <div v-if="activeNodeBranches.length > 0" class="mt-3 space-y-2">
                <div
                  v-for="branch in activeNodeBranches"
                  :key="`active-branch-${branch.branchId}`"
                  class="rounded-2xl bg-[var(--el-fill-color-light)] px-4 py-3 text-sm"
                >
                  {{ branch.fromNodeId }} → {{ branch.toNodeId }}：{{
                    branch.triggerRule || '待填写触发规则'
                  }}
                </div>
              </div>
              <p
                v-else
                class="mt-3 text-sm text-[var(--el-text-color-secondary)]"
              >
                当前节点还没有显式分支，可点击“从当前节点新增分支”快速补到后续节点。
              </p>
            </div>
          </div>
        </aside>
      </div>

      <div class="mt-6 flex flex-wrap items-center justify-between gap-4">
        <div class="min-h-6 text-sm">
          <span v-if="saveMessage" class="text-[var(--el-color-success)]">{{
            saveMessage
          }}</span>
          <span v-else-if="errorMessage" class="text-[var(--el-color-danger)]">
            {{ errorMessage }}
          </span>
        </div>
        <div class="flex flex-wrap gap-3">
          <button
            class="larp-creator-btn-secondary rounded-full px-6 py-3 text-sm font-medium"
            type="button"
            @click="handleVerifySavedDraft"
          >
            前往保存验证
          </button>
          <button
            data-testid="save-plot-draft"
            :disabled="saving"
            class="larp-creator-btn-primary rounded-full px-6 py-3 text-sm font-medium disabled:opacity-60"
            type="button"
            @click="handleSave"
          >
            {{ saving ? '保存中...' : '保存剧情草稿' }}
          </button>
        </div>
      </div>
    </section>
  </CreatorWorkbenchLayout>
</template>
