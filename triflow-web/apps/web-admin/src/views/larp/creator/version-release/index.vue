<script setup lang="ts">
import { onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = [
  { label: '返回创作台', to: '/creator/scripts' },
  { label: '进入审核队列', to: '/admin/review-queue', type: 'primary' as const },
];

const apiContracts = [
  {
    label: '提交发布申请',
    method: 'POST' as const,
    path: '/larp/creator/script-versions/{versionId}/release',
    note: '用于发布版本并进入待审核或可匹配状态。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '承接完成度确认、发布说明与是否进入匹配流程的选择。',
      '后续可增加发布风险提示和审核状态回显。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionRelease');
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
    description="发布页骨架为提交审核和进入匹配流程的最后一步留好了接口落点，后续只需继续补表单和结果反馈。"
    page-key="creatorVersionRelease"
    route-hint="/creator/script-versions/:versionId/release"
    title="发布页"
  />
</template>
