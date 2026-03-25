<script setup lang="ts">
import { onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = [
  { label: '返回玩家大厅', to: '/player/lobby', type: 'primary' as const },
  { label: '回到剧本房间', to: `/player/sessions/${larpStore.sampleRouteParams.sessionId}` },
];

const apiContracts = [
  {
    label: '查询会话结算',
    method: 'GET' as const,
    path: '/larp/player/sessions/{sessionId}/settlement',
    note: '提供结局摘要、阵营结果、角色结果与复盘亮点。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '收束单局体验，作为玩家从房间返回大厅的出口页。',
      '后续可补结局视觉层、复盘时间线和角色评分反馈。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('playerSettlement');
  larpStore.updateCurrentContext({
    sessionId: String(route.params.sessionId ?? larpStore.sampleRouteParams.sessionId),
  });
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="结算页骨架保留了结局和复盘的固定落点，后续可以逐步扩展为更完整的局后总结体验。"
    page-key="playerSettlement"
    route-hint="/player/sessions/:sessionId/settlement"
    title="结算页"
  />
</template>
