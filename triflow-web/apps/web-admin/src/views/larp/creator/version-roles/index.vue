<script setup lang="ts">
import type { CreatorAiAssistResult } from '#/api/larp/types';

import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';

import { ElMessageBox } from 'element-plus';

import {
  createAiAssistTask,
  getCreatorScriptDetail,
  getCreatorVersionWorkspace,
  saveVersionRoles,
} from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorAiInlinePanel from '../components/creator-ai-inline-panel.vue';
import CreatorAiModelSelect from '../components/creator-ai-model-select.vue';
import { useCreatorAiModelSelection } from '../creator-ai-model-selection';
import { extractAiField, parseAiLineList } from '../creator-ai-parser';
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

interface RoleDraft {
  goalsText: string;
  privateSetting: string;
  publicSetting: string;
  roleId: string;
  roleName: string;
  roleType: 'AI_NPC' | 'PLAYER';
  speakingStyle: string;
  taboosText: string;
}

interface RoleCandidate extends RoleDraft {
  riskNotes: string[];
}

function createEmptyRole(roleType: 'AI_NPC' | 'PLAYER' = 'PLAYER'): RoleDraft {
  return {
    roleId: '',
    roleName: '',
    roleType,
    publicSetting: '',
    privateSetting: '',
    speakingStyle: roleType === 'AI_NPC' ? '古雅含蓄' : '克制沉稳',
    goalsText: '',
    taboosText: '',
  };
}

const roles = ref<RoleDraft[]>([createEmptyRole()]);
const npcRoles = computed(() =>
  roles.value
    .filter((role) => role.roleType === 'AI_NPC')
    .map((role) => ({
      roleName: role.roleName.trim() || '未命名 NPC',
      publicSetting: role.publicSetting.trim(),
      speakingStyle: role.speakingStyle.trim(),
      goals: role.goalsText
        .split('\n')
        .map((item) => item.trim())
        .filter(Boolean),
    })),
);

const saving = ref(false);
const errorMessage = ref('');
const successMessage = ref('');
const aiInstruction = ref('');
const aiGenerating = ref(false);
const aiErrorMessage = ref('');
const aiTargetIndex = ref<null | number>(null);
const aiCandidates = ref<RoleCandidate[]>([]);

const aiTargetRole = computed(() =>
  aiTargetIndex.value === null
    ? null
    : (roles.value[aiTargetIndex.value] ?? null),
);

function addRole(roleType: 'AI_NPC' | 'PLAYER' = 'AI_NPC') {
  roles.value = [...roles.value, createEmptyRole(roleType)];
  successMessage.value = '';
  errorMessage.value = '';
}

async function removeRole(index: number) {
  if (!roles.value[index]) {
    return;
  }
  const roleName =
    roles.value[index].roleName.trim() || `未命名角色 ${index + 1}`;

  try {
    await ElMessageBox.confirm(`确认删除「${roleName}」吗？`, '删除确认', {
      cancelButtonText: '取消',
      confirmButtonText: '删除',
      type: 'warning',
    });
  } catch {
    return;
  }

  if (roles.value.length === 1) {
    roles.value = [createEmptyRole()];
    closeAiAssist();
  } else {
    roles.value = roles.value.filter((_, roleIndex) => roleIndex !== index);
    if (aiTargetIndex.value === index) {
      closeAiAssist();
    } else if (aiTargetIndex.value !== null && aiTargetIndex.value > index) {
      aiTargetIndex.value -= 1;
    }
  }

  successMessage.value = '';
  errorMessage.value = '';
}

function applyPersistedRoles(
  definitions: Array<{
    goals: string[];
    privateSetting: string;
    publicSetting: string;
    roleId: string;
    roleName: string;
    roleType: 'AI_NPC' | 'PLAYER';
    speakingStyle: string;
    taboos: string[];
  }>,
) {
  roles.value =
    definitions.length > 0
      ? definitions.map((role) => ({
          roleId: role.roleId,
          roleName: role.roleName,
          roleType: role.roleType,
          publicSetting: role.publicSetting,
          privateSetting: role.privateSetting,
          speakingStyle:
            role.speakingStyle ||
            (role.roleType === 'AI_NPC' ? '古雅含蓄' : '克制沉稳'),
          goalsText: role.goals.join('\n'),
          taboosText: role.taboos.join('\n'),
        }))
      : [createEmptyRole()];
}

function normalizeAiListText(value: unknown) {
  if (Array.isArray(value)) {
    const rawItems = value.map(String).filter((item) => item.length > 0);
    const trimmedItems = rawItems.map((item) => item.trim()).filter(Boolean);
    const rawText = isLikelyCharacterFragments(trimmedItems)
      ? rawItems.join('').trim()
      : trimmedItems.join('\n');
    return parseAiLineList(rawText).join('\n');
  }
  if (typeof value === 'string') {
    return parseAiLineList(value).join('\n');
  }
  return '';
}

function isLikelyCharacterFragments(items: string[]) {
  if (items.length < 8) {
    return false;
  }
  const contentItems = items.filter(
    (item) => item.replaceAll(/\s/g, '').length > 0,
  );
  if (contentItems.length === 0) {
    return false;
  }
  const shortItemCount = contentItems.filter(
    (item) => [...item].length <= 2,
  ).length;
  const meaningfulItemCount = contentItems.filter((item) =>
    /[\u4E00-\u9FFFA-Z0-9]/i.test(item),
  ).length;
  return (
    shortItemCount / contentItems.length >= 0.9 && meaningfulItemCount >= 6
  );
}

function parseRoleCandidate(
  response: CreatorAiAssistResult,
  roleType: 'AI_NPC' | 'PLAYER',
): RoleCandidate {
  const suggestions = response.suggestions ?? [];
  const structuredPayload = response.structuredPayload ?? {};
  const structuredRoleType =
    typeof structuredPayload.roleType === 'string' &&
    ['AI_NPC', 'PLAYER'].includes(structuredPayload.roleType)
      ? (structuredPayload.roleType as 'AI_NPC' | 'PLAYER')
      : roleType;
  const roleName =
    (typeof structuredPayload.roleName === 'string'
      ? structuredPayload.roleName.trim()
      : '') ||
    extractAiField(suggestions, '角色名称') ||
    (structuredRoleType === 'AI_NPC' ? '候选 AI 角色' : '候选玩家角色');
  const publicSetting =
    (typeof structuredPayload.publicSetting === 'string'
      ? structuredPayload.publicSetting.trim()
      : '') || extractAiField(suggestions, '公开设定');
  const privateSetting =
    (typeof structuredPayload.privateSetting === 'string'
      ? structuredPayload.privateSetting.trim()
      : '') || extractAiField(suggestions, '私有设定');
  const speakingStyle =
    (typeof structuredPayload.speakingStyle === 'string'
      ? structuredPayload.speakingStyle.trim()
      : '') ||
    extractAiField(suggestions, '说话风格') ||
    (structuredRoleType === 'AI_NPC' ? '古雅含蓄' : '克制沉稳');
  const goalsText =
    normalizeAiListText(structuredPayload.goals) ||
    parseAiLineList(extractAiField(suggestions, '角色目标')).join('\n');
  const taboosText =
    normalizeAiListText(structuredPayload.taboos) ||
    parseAiLineList(extractAiField(suggestions, '禁忌边界')).join('\n');

  return {
    roleId: '',
    roleName,
    roleType: structuredRoleType,
    publicSetting,
    privateSetting,
    speakingStyle,
    goalsText,
    taboosText,
    riskNotes: response.riskNotes ?? [],
  };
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

async function handleGenerateRoleCandidate() {
  aiErrorMessage.value = '';
  successMessage.value = '';
  aiGenerating.value = true;

  try {
    await ensureCreatorScriptContext();

    const targetRole = aiTargetRole.value;
    if (!targetRole) {
      throw new Error('请先选择要辅助生成的角色。');
    }
    if (!aiInstruction.value.trim()) {
      throw new Error('请先输入你对角色的模糊想法。');
    }

    const response = await createAiAssistTask({
      scriptId: String(larpStore.currentContext.scriptId),
      scriptVersionId: versionId.value,
      assistType: 'REWRITE_SETTING',
      scene: 'ROLE_EDITOR',
      modelConfigId: getSelectedAiModelConfigId(),
      contextPayload: {
        currentRole: {
          roleType: targetRole.roleType,
          publicSetting: targetRole.publicSetting,
          privateSetting: targetRole.privateSetting,
          speakingStyle: targetRole.speakingStyle,
        },
      },
      worldType: larpStore.creatorScriptDraft.worldType.trim(),
      sourceText: [
        larpStore.creatorScriptDraft.summary,
        targetRole.publicSetting,
        targetRole.privateSetting,
      ]
        .filter(Boolean)
        .join('\n'),
      instruction: [
        '请只围绕单个角色输出候选，不要生成剧情幕次，不要输出与角色无关的内容。',
        '请尽量按字段给出：角色名称、公开设定、私有设定、说话风格、角色目标、禁忌边界。',
        aiInstruction.value.trim(),
      ].join('\n'),
      constraints: [
        `题材：${larpStore.creatorScriptDraft.theme.trim() || '待确认'}`,
        `世界观：${larpStore.creatorScriptDraft.worldType.trim() || '待确认'}`,
        `角色类型：${targetRole.roleType === 'AI_NPC' ? 'AI NPC' : '玩家角色'}`,
        '请按以下字段返回候选：角色名称、公开设定、私有设定、说话风格、角色目标、禁忌边界',
      ],
    });

    aiCandidates.value = [parseRoleCandidate(response, targetRole.roleType)];
  } catch (error) {
    aiErrorMessage.value =
      error instanceof Error
        ? error.message
        : '角色 AI 候选生成失败，请稍后重试。';
  } finally {
    aiGenerating.value = false;
  }
}

function adoptRoleCandidate(index: number) {
  const targetIndex = aiTargetIndex.value;
  const candidate = aiCandidates.value[index];

  if (targetIndex === null || !roles.value[targetIndex] || !candidate) {
    return;
  }

  roles.value[targetIndex] = {
    ...roles.value[targetIndex],
    roleName: candidate.roleName,
    roleType: candidate.roleType,
    publicSetting: candidate.publicSetting,
    privateSetting: candidate.privateSetting,
    speakingStyle: candidate.speakingStyle,
    goalsText: candidate.goalsText,
    taboosText: candidate.taboosText,
  };
  successMessage.value = 'AI 候选已写入当前角色草稿';
  closeAiAssist();
}

async function loadPersistedRoles() {
  errorMessage.value = '';
  larpStore.setPageStatus('creatorVersionRoles', 'LOADING');

  try {
    const workspace = await getCreatorVersionWorkspace(versionId.value);
    larpStore.updateCurrentContext({
      scriptId: workspace.scriptId,
      versionId: workspace.versionId,
    });
    applyPersistedRoles(workspace.roleDefinitions);
    larpStore.setPageStatus('creatorVersionRoles', 'EDITING');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '角色设定加载失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionRoles', 'ERROR');
  }
}

async function handleSave() {
  saving.value = true;
  errorMessage.value = '';
  successMessage.value = '';
  larpStore.setPageStatus('creatorVersionRoles', 'SAVING');

  try {
    await saveVersionRoles(versionId.value, {
      versionId: versionId.value,
      roles: roles.value.map((role) => ({
        roleId: role.roleId || undefined,
        roleName: role.roleName.trim(),
        roleType: role.roleType,
        publicSetting: role.publicSetting.trim(),
        privateSetting: role.privateSetting.trim() || undefined,
        speakingStyle: role.speakingStyle.trim() || undefined,
        goals: role.goalsText
          .split('\n')
          .map((item) => item.trim())
          .filter(Boolean),
        taboos: role.taboosText
          .split('\n')
          .map((item) => item.trim())
          .filter(Boolean),
      })),
    });
    successMessage.value = '已保存';
    larpStore.setPageStatus('creatorVersionRoles', 'READY');
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '角色设定保存失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionRoles', 'ERROR');
  } finally {
    saving.value = false;
  }
}

onMounted(async () => {
  larpStore.markVisited('creatorVersionRoles');
  larpStore.updateCurrentContext({ versionId: versionId.value });
  await loadPersistedRoles();
});
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="roles"
    section-label="创作工作台 / 角色设定"
    title="角色设定页"
    :version-id="versionId"
    description="这里承接玩家角色与 AI NPC 的设定录入，优先服务主链路演示，不扩展高级关系网与协同编辑。"
  >
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-extra-light)] p-6"
    >
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="space-y-2">
          <p
            class="text-xs uppercase tracking-[0.24em] text-[var(--el-text-color-secondary)]"
          >
            AI NPC 出场说明
          </p>
          <h3 class="text-lg font-semibold text-[var(--el-text-color-primary)]">
            先明确有哪些 NPC、他们承担什么作用、如何辅助玩家
          </h3>
          <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
            这里汇总当前版本的 AI NPC。创作者应至少说明每个 NPC
            的公开身份、可提供的信息或推进作用，避免玩家进入房间后不知道该向谁提问。
          </p>
        </div>
        <div
          class="rounded-full border border-[var(--el-border-color)] bg-white px-4 py-2 text-sm text-[var(--el-text-color-secondary)]"
        >
          当前 AI NPC：{{ npcRoles.length }} 位
        </div>
      </div>

      <div v-if="npcRoles.length > 0" class="mt-5 grid gap-4 xl:grid-cols-2">
        <article
          v-for="npc in npcRoles"
          :key="npc.roleName"
          class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
        >
          <div class="flex items-center justify-between gap-3">
            <div>
              <h4
                class="text-base font-semibold text-[var(--el-text-color-primary)]"
              >
                {{ npc.roleName }}
              </h4>
              <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                说话风格：{{ npc.speakingStyle || '待补充' }}
              </p>
            </div>
            <span
              class="rounded-full bg-[var(--el-color-primary-light-9)] px-3 py-1 text-xs font-medium text-[var(--el-color-primary)]"
            >
              AI NPC
            </span>
          </div>

          <div class="mt-4 space-y-3">
            <div>
              <p
                class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
              >
                作用定位
              </p>
              <p
                class="mt-2 text-sm leading-6 text-[var(--el-text-color-primary)]"
              >
                {{
                  npc.publicSetting ||
                  '待补充 NPC 的公开身份、掌握的信息与登场职责。'
                }}
              </p>
            </div>

            <div>
              <p
                class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
              >
                可如何辅助玩家
              </p>
              <ul v-if="npc.goals.length > 0" class="mt-2 space-y-1">
                <li
                  v-for="goal in npc.goals"
                  :key="`${npc.roleName}-${goal}`"
                  class="text-sm leading-6 text-[var(--el-text-color-primary)]"
                >
                  - {{ goal }}
                </li>
              </ul>
              <p
                v-else
                class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                待补充 NPC
                能回答哪些问题、能解释哪些线索、会在什么阶段推动剧情。
              </p>
            </div>
          </div>
        </article>
      </div>

      <p v-else class="mt-5 text-sm text-[var(--el-text-color-secondary)]">
        当前还没有 AI NPC。至少补一位能承接开局口供或线索解释的
        NPC，再进入剧情编排会更稳。
      </p>
    </section>

    <CreatorAiModelSelect v-model="selectedAiModelConfigId" class="mb-6" />

    <section
      v-for="(role, index) in roles"
      :key="`${index}-${role.roleType}`"
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="mb-5 flex flex-wrap items-center justify-between gap-3">
        <div>
          <p
            class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
          >
            Role {{ index + 1 }}
          </p>
          <h3
            class="mt-1 text-base font-semibold text-[var(--el-text-color-primary)]"
          >
            {{ role.roleName.trim() || `未命名角色 ${index + 1}` }}
          </h3>
        </div>
        <button
          :data-testid="`delete-role-${index}`"
          class="rounded-full border border-[var(--el-color-danger-light-5)] px-4 py-2 text-sm font-medium text-[var(--el-color-danger)] transition hover:border-[var(--el-color-danger)] hover:bg-[var(--el-color-danger-light-9)]"
          type="button"
          @click="removeRole(index)"
        >
          删除角色
        </button>
      </div>

      <div class="grid gap-4 md:grid-cols-2">
        <label class="space-y-2">
          <span class="text-sm font-medium">角色名称</span>
          <input
            :data-testid="`role-name-${index}`"
            v-model="role.roleName"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="输入角色名"
            type="text"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">角色类型</span>
          <select
            v-model="role.roleType"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          >
            <option value="PLAYER">玩家角色</option>
            <option value="AI_NPC">AI NPC</option>
          </select>
        </label>
      </div>

      <div class="mt-4 flex justify-end">
        <button
          :data-testid="`role-ai-assist-${index}`"
          class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
          type="button"
          @click="openAiAssist(index)"
        >
          AI 补全此角色
        </button>
      </div>

      <CreatorAiInlinePanel
        :panel-test-id="`role-ai-inline-panel-${index}`"
        title="AI 角色辅助"
        description="输入一个模糊想法，先生成候选角色草案，再决定是否采纳到当前表单。"
        :visible="aiTargetIndex === index"
        :instruction="aiInstruction"
        instruction-test-id="role-ai-instruction"
        instruction-placeholder="例如：我想要一个表面忠诚、实际有私心的权臣角色。"
        :loading="aiGenerating"
        generate-test-id="generate-role-ai-candidate"
        generate-label="生成候选角色"
        :error-message="aiErrorMessage"
        @close="closeAiAssist"
        @generate="handleGenerateRoleCandidate"
        @update:instruction="handleAiInstructionUpdate"
      >
        <div
          v-for="(candidate, candidateIndex) in aiCandidates"
          :key="`${candidateIndex}-${candidate.roleName}`"
          class="mt-4 rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div class="space-y-2">
              <h4 class="text-base font-medium">{{ candidate.roleName }}</h4>
              <p class="text-sm text-[var(--el-text-color-secondary)]">
                {{ candidate.roleType }}
              </p>
            </div>
            <button
              :data-testid="`adopt-role-ai-candidate-${candidateIndex}`"
              class="larp-creator-btn-primary rounded-full px-4 py-2 text-sm font-medium"
              type="button"
              @click="adoptRoleCandidate(candidateIndex)"
            >
              采纳到当前角色
            </button>
          </div>

          <dl class="mt-4 grid gap-4 md:grid-cols-2">
            <div class="space-y-2">
              <dt class="text-sm font-medium">公开设定</dt>
              <dd
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.publicSetting }}
              </dd>
            </div>
            <div class="space-y-2">
              <dt class="text-sm font-medium">私有设定</dt>
              <dd
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.privateSetting }}
              </dd>
            </div>
            <div class="space-y-2">
              <dt class="text-sm font-medium">说话风格</dt>
              <dd
                class="text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.speakingStyle }}
              </dd>
            </div>
            <div class="space-y-2">
              <dt class="text-sm font-medium">角色目标</dt>
              <dd
                class="whitespace-pre-line text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.goalsText }}
              </dd>
            </div>
            <div class="space-y-2 md:col-span-2">
              <dt class="text-sm font-medium">禁忌边界</dt>
              <dd
                class="whitespace-pre-line text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ candidate.taboosText }}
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
        </div>
      </CreatorAiInlinePanel>

      <label class="mt-4 block space-y-2">
        <span class="text-sm font-medium">公开设定</span>
        <textarea
          :data-testid="`role-public-setting-${index}`"
          v-model="role.publicSetting"
          class="min-h-28 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="描述身份、表面立场与他人可知信息"
        ></textarea>
      </label>

      <label class="mt-4 block space-y-2">
        <span class="text-sm font-medium">私有设定</span>
        <textarea
          :data-testid="`role-private-setting-${index}`"
          v-model="role.privateSetting"
          class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
          placeholder="描述仅角色本人知晓的秘密、限制与隐瞒信息"
        ></textarea>
      </label>

      <div class="mt-4 grid gap-4 md:grid-cols-3">
        <label class="space-y-2 md:col-span-1">
          <span class="text-sm font-medium">说话风格</span>
          <input
            :data-testid="`role-speaking-style-${index}`"
            v-model="role.speakingStyle"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="如：克制沉稳"
            type="text"
          />
        </label>
        <label class="space-y-2 md:col-span-1">
          <span class="text-sm font-medium">角色目标</span>
          <textarea
            :data-testid="`role-goals-${index}`"
            v-model="role.goalsText"
            class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="每行一个目标"
          ></textarea>
        </label>
        <label class="space-y-2 md:col-span-1">
          <span class="text-sm font-medium">禁忌边界</span>
          <textarea
            :data-testid="`role-taboos-${index}`"
            v-model="role.taboosText"
            class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="每行一个禁忌"
          ></textarea>
        </label>
      </div>
    </section>

    <div class="flex flex-wrap justify-center gap-3">
      <button
        data-testid="add-role"
        class="larp-creator-btn-secondary rounded-full px-6 py-3 text-sm font-medium"
        type="button"
        @click="addRole('PLAYER')"
      >
        添加玩家角色
      </button>
      <button
        data-testid="add-ai-role"
        class="larp-creator-btn-accent rounded-full px-6 py-3 text-sm font-medium"
        type="button"
        @click="addRole('AI_NPC')"
      >
        添加 AI NPC
      </button>
    </div>

    <section class="larp-creator-note rounded-2xl p-5">
      <p v-if="successMessage" class="text-sm text-[var(--el-color-success)]">
        {{ successMessage }}
      </p>
      <p v-else-if="errorMessage" class="text-sm text-[var(--el-color-danger)]">
        {{ errorMessage }}
      </p>
      <p v-else class="text-sm text-[var(--el-text-color-secondary)]">
        先完成主角色录入即可进入下一步，关系网与复杂阵营联动本轮不展开。
      </p>
    </section>

    <div class="flex justify-end">
      <button
        data-testid="save-roles"
        :disabled="saving"
        class="larp-creator-btn-primary rounded-full px-6 py-3 text-sm font-medium disabled:opacity-60"
        type="button"
        @click="handleSave"
      >
        {{ saving ? '保存中...' : '保存角色设定' }}
      </button>
    </div>
  </CreatorWorkbenchLayout>
</template>
