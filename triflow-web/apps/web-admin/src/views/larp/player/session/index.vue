<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '查看示例结算页',
    to: `/player/sessions/${larpStore.sampleRouteParams.sessionId}/settlement`,
    type: 'primary' as const,
  },
  { label: '返回开局页', to: `/player/rooms/${larpStore.sampleRouteParams.roomId}/opening` },
]);

const apiContracts = [
  {
    label: '查询会话上下文',
    method: 'GET' as const,
    path: '/larp/player/sessions/{sessionId}/context',
    note: '提供当前阶段、角色信息、可见线索与最近事件。',
  },
  {
    label: '提交互动动作',
    method: 'POST' as const,
    path: '/larp/player/sessions/{sessionId}/actions',
    note: '承接说话、调查、决策和使用线索等动作。',
  },
  {
    label: '查询事件时间线',
    method: 'GET' as const,
    path: '/larp/player/sessions/{sessionId}/timeline',
    note: '用于局内回看和理解剧情推进。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '作为 MVP 核心页面，后续将容纳场景区、NPC 对话区、动作输入区、线索区和时间线区。',
      'Three.js 场景当前仅保留嵌入式承载位，未展开复杂场景细节。',
    ],
  },
  {
    title: '实时能力预留',
    items: [
      '文档已规划 `/api/larp/player/sessions/{sessionId}/stream`，当前只做接口位说明。',
      '后续可在本页单独接入 SSE 或 WebSocket。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('playerSession');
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
    description="剧本房间骨架已经把局内互动需要的主要接口和区块落位，后续可以在这个页壳上分块补功能。"
    page-key="playerSession"
    route-hint="/player/sessions/:sessionId"
    title="剧本房间"
  />
</template>
