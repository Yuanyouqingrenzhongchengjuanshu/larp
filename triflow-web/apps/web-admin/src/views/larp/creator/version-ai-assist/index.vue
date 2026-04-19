<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import CreatorWorkbenchLayout from '../creator-workbench-layout.vue';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const versionId = computed(() =>
  String(route.params.versionId ?? larpStore.currentContext.versionId ?? larpStore.sampleRouteParams.versionId),
);

larpStore.markVisited('creatorVersionAiAssist');
larpStore.setCreatorIdentifiers({ versionId: versionId.value });
larpStore.setPageStatus('creatorVersionAiAssist', 'READY');

async function handleGoToPlot() {
  await router.push(`/creator/script-versions/${versionId.value}/plot`);
}
</script>

<template>
  <CreatorWorkbenchLayout
    active-key="plot"
    section-label="创作工作台 / 已封存入口"
    title="AI 辅助备用页已封存"
    :version-id="versionId"
    description="独立 AI 辅助页已经退出创作主流程。当前只保留说明和回跳能力，不再发起 AI 请求，也不再承担任何剧情写入动作。"
  >
    <section class="rounded-2xl border border-[var(--el-color-warning-light-5)] bg-[var(--el-color-warning-light-9)] p-5">
      <h2 class="text-base font-medium">该页面不再是创作主链路</h2>
      <p class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]">
        该页面已经从创作主流程中封存。建议优先在主档、角色、剧情、线索页面内使用 AI 工具。
      </p>
      <p class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]">
        该页面不再承担剧情写入动作。请转到剧情编排页，使用页内 AI 工具选择性采纳。
      </p>
    </section>

    <section class="grid gap-6 lg:grid-cols-[1.05fr_0.95fr]">
      <div class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
        <h2 class="text-lg font-medium">后续建议</h2>
        <ul class="mt-4 space-y-3 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          <li>在 `剧情编排` 页内补充剧情意图，生成候选节点与分支。</li>
          <li>在 `角色设定` 页内为单个角色生成候选设定，再决定是否采纳。</li>
          <li>在 `线索定义` 页内补充线索候选，保持线索与剧情推进一致。</li>
        </ul>
      </div>

      <div class="space-y-4 rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
        <h2 class="text-lg font-medium">推荐动作</h2>
        <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
          当前版本建议直接回到剧情编排页，在画布旁使用页内 AI 工具完成局部创作，不再经过独立 AI 页面。
        </p>
        <div class="rounded-2xl border border-dashed border-[var(--el-border-color)] p-4 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          前往剧情编排后，你可以按节点或阶段局部补写，避免 AI 结果覆盖已有剧情。
        </div>
        <div class="flex justify-end">
          <button
            data-testid="go-to-plot-inline-ai"
            class="larp-creator-btn-primary rounded-full px-6 py-3 text-sm font-medium"
            type="button"
            @click="handleGoToPlot"
          >
            前往剧情编排页
          </button>
        </div>
      </div>
    </section>
  </CreatorWorkbenchLayout>
</template>
