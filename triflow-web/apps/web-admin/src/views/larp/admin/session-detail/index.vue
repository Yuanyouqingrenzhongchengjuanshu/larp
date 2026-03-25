<script setup lang="ts">
import { onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = [
  { label: '返回风险事件', to: '/admin/risk-events' },
  {
    label: '查看玩家房间页',
    to: `/player/sessions/${larpStore.sampleRouteParams.sessionId}`,
    type: 'primary' as const,
  },
];

const apiContracts = [
  {
    label: '查询会话详情',
    method: 'GET' as const,
    path: '/larp/admin/sessions/{sessionId}',
    note: '承接会话摘要、当前阶段、风险摘要和最近事件。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '为管理员提供单局会话的只读观察入口。',
      '本轮不提供强制终止房间、强制结算等高风险操作。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('adminSessionDetail');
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
    description="会话详情页骨架仅承接查询能力，不触碰高风险状态流转，后续可直接补事件时间线与风险摘要面板。"
    page-key="adminSessionDetail"
    route-hint="/admin/sessions/:sessionId"
    title="会话详情页"
  />
</template>
