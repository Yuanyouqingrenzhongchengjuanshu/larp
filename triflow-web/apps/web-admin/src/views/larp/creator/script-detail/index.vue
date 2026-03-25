<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入示例版本总览',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/overview`,
    type: 'primary' as const,
  },
  { label: '返回创作台', to: '/creator/scripts' },
]);

const apiContracts = [
  {
    label: '查询剧本详情',
    method: 'GET' as const,
    path: '/larp/creator/scripts/{scriptId}',
    note: '提供剧本主档、版本列表和当前可编辑版本。',
  },
  {
    label: '创建剧本版本',
    method: 'POST' as const,
    path: '/larp/creator/scripts/{scriptId}/versions',
    note: '用于从主档进入版本工作台。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '作为主档与版本工作台之间的中间页，负责展示版本列表。',
      '后续可补版本状态、版本复制与进入当前版本的快捷入口。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorScriptDetail');
  larpStore.updateCurrentContext({
    scriptId: String(route.params.scriptId ?? larpStore.sampleRouteParams.scriptId),
  });
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="剧本总览页骨架已经为版本列表和版本创建留出位置，后续可以逐步替换为真实主档与版本信息。"
    page-key="creatorScriptDetail"
    route-hint="/creator/scripts/:scriptId"
    title="剧本总览页"
  />
</template>
