<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入角色编辑',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/roles`,
    type: 'primary' as const,
  },
  {
    label: '进入剧情编排',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/plot`,
  },
]);

const apiContracts = [
  {
    label: '查询版本工作台总览',
    method: 'GET' as const,
    path: '/larp/creator/script-versions/{versionId}/overview',
    note: '承接完成度、角色数量、节点数量和发布状态。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '作为版本工作台的总入口，汇总当前版本的结构完成度。',
      '后续可补导航卡片、统计面板与版本切换信息。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionOverview');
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
    description="版本总览页骨架已经给角色、剧情、线索、AI 辅助和发布五个子页留好了导流入口。"
    page-key="creatorVersionOverview"
    route-hint="/creator/script-versions/:versionId/overview"
    title="版本总览页"
  />
</template>
