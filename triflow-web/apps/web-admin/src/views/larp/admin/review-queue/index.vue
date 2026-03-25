<script setup lang="ts">
import { computed, onMounted } from 'vue';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();

const actions = computed(() => [
  {
    label: '查看示例审核详情',
    to: `/admin/scripts/${larpStore.sampleRouteParams.scriptId}/review`,
    type: 'primary' as const,
  },
  { label: '查看风险事件', to: '/admin/risk-events' },
]);

const apiContracts = [
  {
    label: '查询待审核剧本',
    method: 'GET' as const,
    path: '/larp/admin/scripts/review-queue',
    note: '承接审核列表、状态筛选与关键字查询。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '作为管理端入口页，承接待治理剧本版本列表。',
      '后续可扩展状态筛选、创作者筛选和快捷审核入口。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('adminReviewQueue');
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="审核队列页骨架已经为列表查询和审核详情跳转留出位置，后续可以直接接入表格和筛选器。"
    page-key="adminReviewQueue"
    route-hint="/admin/review-queue"
    title="审核队列页"
  />
</template>
