<script setup lang="ts">
import type { CreatorScriptDetail, CreatorVersionWorkspaceVO } from '#/api/larp/types';

import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';

import { getCreatorScriptDetail, getCreatorVersionWorkspace } from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';

import CreatorWorkbenchLayout from '../creator-workbench-layout.vue';

const route = useRoute();
const larpStore = useLarpStore();

const versionId = computed(() =>
  String(
    route.params.versionId
    ?? larpStore.currentContext.versionId
    ?? larpStore.sampleRouteParams.versionId,
  ),
);

const workspace = ref<CreatorVersionWorkspaceVO | null>(null);
const scriptDetail = ref<CreatorScriptDetail | null>(null);
const loading = ref(false);
const errorMessage = ref('');

const nextStep = computed(() => {
  if (!workspace.value || workspace.value.roleCount === 0) {
    return {
      label: '下一步建议：补角色设定',
      to: `/creator/script-versions/${versionId.value}/roles`,
    };
  }
  if (workspace.value.plotNodeCount === 0) {
    return {
      label: '下一步建议：补剧情编排',
      to: `/creator/script-versions/${versionId.value}/plot`,
    };
  }
  if (workspace.value.clueCount === 0) {
    return {
      label: '下一步建议：补线索定义',
      to: `/creator/script-versions/${versionId.value}/clues`,
    };
  }
  if (workspace.value.releaseStatus === 'DRAFT') {
    return {
      label: '下一步建议：提交发布申请',
      to: `/creator/script-versions/${versionId.value}/release`,
    };
  }
  return {
    label: '继续回到剧情编排',
    to: `/creator/script-versions/${versionId.value}/plot`,
  };
});

const statCards = computed(() => [
  {
    label: '完成度',
    value: `${workspace.value?.completionRate ?? 0}%`,
    hint: '按角色、剧情、线索、发布四个工作区计算。',
  },
  {
    label: '剧情节点',
    value: String(workspace.value?.plotNodeCount ?? 0),
    hint: '保存后的主剧情节点数量。',
  },
  {
    label: '主干分支',
    value: String(workspace.value?.plotBranchCount ?? 0),
    hint: '可视化编辑区中当前的主干连接数量。',
  },
  {
    label: '发布状态',
    value: workspace.value?.releaseStatus ?? '待确认',
    hint: '当前版本尚未进入发布审核。',
  },
]);

const quickActions = computed(() => [
  {
    label: '角色设定',
    hint: '补齐玩家角色和 AI NPC 的公开/私有设定。',
    to: `/creator/script-versions/${versionId.value}/roles`,
  },
  {
    label: '剧情编排',
    hint: '继续推进剧情节点、分支和幕次结构。',
    to: `/creator/script-versions/${versionId.value}/plot`,
  },
  {
    label: '线索定义',
    hint: '补齐线索投放规则和验证条件。',
    to: `/creator/script-versions/${versionId.value}/clues`,
  },
]);

const gapChecklist = computed(() => {
  if (!workspace.value) {
    return [];
  }

  return [
    {
      label: '角色设定',
      done: workspace.value.roleCount > 0,
      detail: workspace.value.roleCount > 0 ? `已录入 ${workspace.value.roleCount} 个角色。` : '当前还没有角色设定。',
    },
    {
      label: '剧情编排',
      done: workspace.value.plotNodeCount > 0,
      detail: workspace.value.plotNodeCount > 0 ? `已保存 ${workspace.value.plotNodeCount} 个剧情节点。` : '当前还没有剧情节点。',
    },
    {
      label: '线索定义',
      done: workspace.value.clueCount > 0,
      detail: workspace.value.clueCount > 0 ? `已录入 ${workspace.value.clueCount} 条线索。` : '当前还没有线索定义。',
    },
    {
      label: '发布申请',
      done: workspace.value.releaseStatus !== 'DRAFT',
      detail: workspace.value.releaseStatus !== 'DRAFT' ? `当前状态：${workspace.value.releaseStatus}` : '当前仍处于草稿态，尚未提交发布。',
    },
  ];
});

async function loadWorkspace() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('creatorVersionOverview', 'LOADING');

  try {
    workspace.value = await getCreatorVersionWorkspace(versionId.value);
    scriptDetail.value = null;

    try {
      const detail = await getCreatorScriptDetail(workspace.value.scriptId);
      scriptDetail.value = detail ?? null;
    } catch {
      scriptDetail.value = null;
    }

    larpStore.setCreatorIdentifiers({
      scriptId: workspace.value.scriptId,
      versionId: workspace.value.versionId,
    });
    larpStore.updateCurrentContext({
      scriptId: workspace.value.scriptId,
      versionId: workspace.value.versionId,
    });
    if (scriptDetail.value) {
      larpStore.setCreatorScriptDraft({
        title: scriptDetail.value.title,
        theme: scriptDetail.value.theme,
        worldType: scriptDetail.value.worldType,
        summary: scriptDetail.value.summary ?? '',
      });
    }
    larpStore.setPageStatus('creatorVersionOverview', 'READY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '工作台概览加载失败，请稍后重试。';
    larpStore.setPageStatus('creatorVersionOverview', 'ERROR');
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  larpStore.markVisited('creatorVersionOverview');
  await loadWorkspace();
});
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="overview"
    section-label="创作台工作台 / 主入口"
    title="版本工作台总览"
    :version-id="versionId"
    description="这里作为当前版本的创作主入口，集中展示剧本基础信息、工作区快捷入口和当前缺口。版本历史与高级管理下沉到次级页。"
  >
    <template #header-actions>
      <RouterLink
        :to="nextStep.to"
        class="larp-creator-btn-primary rounded-full px-5 py-3 text-sm font-medium"
      >
        {{ nextStep.label }}
      </RouterLink>
    </template>

    <section
      v-if="errorMessage"
      class="rounded-2xl border border-[var(--el-color-danger-light-5)] bg-[var(--el-color-danger-light-9)] p-5 text-sm text-[var(--el-color-danger)]"
    >
      {{ errorMessage }}
    </section>

    <section v-else class="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
      <article
        v-for="card in statCards"
        :key="card.label"
        class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
      >
        <p class="text-sm text-[var(--el-text-color-secondary)]">{{ card.label }}</p>
        <p class="mt-3 text-3xl font-semibold text-[var(--el-text-color-primary)]">
          {{ loading ? '--' : card.value }}
        </p>
        <p class="mt-3 text-sm leading-6 text-[var(--el-text-color-secondary)]">{{ card.hint }}</p>
      </article>
    </section>

    <section class="grid gap-6 lg:grid-cols-[1.1fr_0.9fr]">
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
        <div class="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 class="text-lg font-medium">剧本基础信息</h2>
            <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
              当前版本围绕这份剧本主档继续推进创作。
            </p>
          </div>
          <RouterLink
            v-if="workspace"
            data-testid="open-script-advanced"
            :to="`/creator/scripts/${workspace.scriptId}`"
            class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
          >
            版本历史与高级管理
          </RouterLink>
        </div>

        <dl class="mt-6 grid gap-4 md:grid-cols-2">
          <div class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4">
            <dt class="text-sm text-[var(--el-text-color-secondary)]">剧本标题</dt>
            <dd class="mt-2 text-base font-medium">{{ scriptDetail?.title || '待确认' }}</dd>
          </div>
          <div class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4">
            <dt class="text-sm text-[var(--el-text-color-secondary)]">题材标签</dt>
            <dd class="mt-2 text-base font-medium">{{ scriptDetail?.theme || '待确认' }}</dd>
          </div>
          <div class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4">
            <dt class="text-sm text-[var(--el-text-color-secondary)]">世界观</dt>
            <dd class="mt-2 text-base font-medium">{{ scriptDetail?.worldType || '待确认' }}</dd>
          </div>
          <div class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4">
            <dt class="text-sm text-[var(--el-text-color-secondary)]">当前状态</dt>
            <dd class="mt-2 text-base font-medium">{{ scriptDetail?.status || '待确认' }}</dd>
          </div>
        </dl>

        <p class="mt-4 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          {{ scriptDetail?.summary || '当前剧本摘要待确认。' }}
        </p>
      </article>

      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
        <div class="flex items-center justify-between gap-3">
          <div>
            <h2 class="text-lg font-medium">保存读回结果</h2>
            <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
              版本 ID：{{ workspace?.versionId || versionId }}
            </p>
          </div>
          <button
            class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
            type="button"
            @click="loadWorkspace"
          >
            刷新验证
          </button>
        </div>

        <dl class="mt-6 space-y-4 text-sm">
          <div class="flex items-center justify-between gap-4 border-b border-[var(--el-border-color-lighter)] pb-4">
            <dt class="text-[var(--el-text-color-secondary)]">角色设定</dt>
            <dd class="font-medium">{{ workspace?.roleCount ?? 0 }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 border-b border-[var(--el-border-color-lighter)] pb-4">
            <dt class="text-[var(--el-text-color-secondary)]">剧情节点</dt>
            <dd class="font-medium">{{ workspace?.plotNodeCount ?? 0 }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 border-b border-[var(--el-border-color-lighter)] pb-4">
            <dt class="text-[var(--el-text-color-secondary)]">主干分支</dt>
            <dd class="font-medium">{{ workspace?.plotBranchCount ?? 0 }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4 border-b border-[var(--el-border-color-lighter)] pb-4">
            <dt class="text-[var(--el-text-color-secondary)]">线索定义</dt>
            <dd class="font-medium">{{ workspace?.clueCount ?? 0 }}</dd>
          </div>
          <div class="flex items-center justify-between gap-4">
            <dt class="text-[var(--el-text-color-secondary)]">最近保存</dt>
            <dd class="font-medium">{{ workspace?.lastSavedAt || '待确认' }}</dd>
          </div>
        </dl>
      </article>
    </section>

    <section class="grid gap-6 lg:grid-cols-[1fr_1fr]">
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
        <div class="flex items-start justify-between gap-4">
          <div>
            <h2 class="text-lg font-medium">快捷入口</h2>
            <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
              保留同一版本上下文，减少在主档页和工作台之间来回跳转。
            </p>
          </div>
        </div>

        <div class="mt-6 grid gap-4 md:grid-cols-2">
          <RouterLink
            v-for="action in quickActions"
            :key="action.label"
            :to="action.to"
            class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-lighter)] p-4 transition hover:border-[var(--creator-border-strong)]"
          >
            <p class="text-base font-medium text-[var(--el-text-color-primary)]">{{ action.label }}</p>
            <p class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]">{{ action.hint }}</p>
          </RouterLink>
        </div>
      </article>

      <article class="larp-creator-note rounded-2xl p-6">
        <h2 class="text-lg font-medium">当前缺口</h2>
        <ul class="mt-4 space-y-3 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          <li
            v-for="item in gapChecklist"
            :key="item.label"
            class="flex items-start justify-between gap-4 rounded-2xl border border-[var(--el-border-color)] bg-[rgba(201,169,110,0.04)] px-4 py-3"
          >
            <div>
              <p class="font-medium text-[var(--el-text-color-primary)]">{{ item.label }}</p>
              <p class="mt-1">{{ item.detail }}</p>
            </div>
            <span class="shrink-0 text-xs font-medium">
              {{ item.done ? '已完成' : '待补充' }}
            </span>
          </li>
          <li>本轮不做：完整多模态素材生成、高级协同编辑。</li>
          <li>如需扩展实时协同、素材工坊或 3D 场景预览，当前仍标记为“待确认”。</li>
        </ul>
      </article>
    </section>
  </CreatorWorkbenchLayout>
</template>
