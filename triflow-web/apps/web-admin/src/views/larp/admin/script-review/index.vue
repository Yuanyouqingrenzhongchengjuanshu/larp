<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  { label: '返回审核队列', to: '/admin/review-queue' },
  {
    label: '查看示例风险事件',
    to: '/admin/risk-events',
    type: 'primary' as const,
  },
]);

const apiContracts = [
  {
    label: '提交治理结果',
    method: 'POST' as const,
    path: '/larp/admin/scripts/{scriptId}/review-decisions',
    note: '承接通过、驳回、退回修改三类治理动作。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '展示待审核版本的基础信息、审核结论输入和说明。',
      '高风险治理操作仍未纳入本轮范围，只保留低风险审核动作。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('adminScriptReview');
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
    description="审核详情页骨架只承接低风险治理动作，后续可以继续补版本信息、审核表单和结果回显。"
    page-key="adminScriptReview"
    route-hint="/admin/scripts/:scriptId/review"
    title="审核详情页"
  />
</template>
