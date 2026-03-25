<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入线索编辑',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/clues`,
    type: 'primary' as const,
  },
  {
    label: '返回版本总览',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/overview`,
  },
]);

const apiContracts = [
  {
    label: '保存剧情图谱',
    method: 'PUT' as const,
    path: '/larp/creator/script-versions/{versionId}/plot-graph',
    note: '承接节点、分支、阶段顺序和触发规则保存。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '组织剧情节点与分支图，是创作主链路的核心结构页。',
      '后续可逐步接入图编辑器或表格式节点编排。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionPlot');
  larpStore.updateCurrentContext({
    versionId: String(route.params.versionId ?? larpStore.sampleRouteParams.versionId),
  });
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="剧情编排页骨架已经把图谱保存接口和节点/分支编辑位置预留出来，适合后续逐步接入画布能力。"
    page-key="creatorVersionPlot"
    route-hint="/creator/script-versions/:versionId/plot"
    title="剧情编排页"
  />
</template>
