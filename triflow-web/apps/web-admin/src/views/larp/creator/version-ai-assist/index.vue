<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入发布页',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/release`,
    type: 'primary' as const,
  },
  {
    label: '返回角色编辑',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/roles`,
  },
]);

const apiContracts = [
  {
    label: '创建 AI 辅助任务',
    method: 'POST' as const,
    path: '/larp/creator/ai-assist/tasks',
    note: '承接补写、润色、扩写等创作辅助任务。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '统一承接创作辅助类型选择、原文输入、约束设置和建议结果展示。',
      '后续可把建议回写到角色、剧情或线索编辑页。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionAiAssist');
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
    description="AI 辅助页骨架已经和内部创作辅助接口契约对齐，后续可直接补任务表单和建议结果面板。"
    page-key="creatorVersionAiAssist"
    route-hint="/creator/script-versions/:versionId/ai-assist"
    title="AI 辅助页"
  />
</template>
