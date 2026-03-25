<script setup lang="ts">
import { computed, onMounted } from 'vue';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();

const actions = computed(() => [
  {
    label: '查看示例会话详情',
    to: `/admin/sessions/${larpStore.sampleRouteParams.sessionId}`,
    type: 'primary' as const,
  },
  { label: '返回审核队列', to: '/admin/review-queue' },
]);

const apiContracts = [
  {
    label: '查询风险事件',
    method: 'GET' as const,
    path: '/larp/admin/sessions/risk-events',
    note: '承接 AI 风险、异常事件和会话筛选。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '查看局内 AI 风险与异常事件，并为会话详情提供入口。',
      '后续可补风险类型过滤、剧本过滤和风险摘要统计。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('adminRiskEvents');
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="风险事件页骨架已经为风险列表和会话跳转落好位置，后续能直接挂表格和筛选器。"
    page-key="adminRiskEvents"
    route-hint="/admin/risk-events"
    title="风险事件页"
  />
</template>
