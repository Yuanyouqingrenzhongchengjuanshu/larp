<script setup lang="ts">
import { onMounted } from 'vue';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();

const actions = [
  { label: '返回创作台', to: '/creator/scripts' },
  {
    label: '查看示例剧本总览',
    to: `/creator/scripts/${larpStore.sampleRouteParams.scriptId}`,
    type: 'primary' as const,
  },
];

const apiContracts = [
  {
    label: '创建剧本主档',
    method: 'POST' as const,
    path: '/larp/creator/scripts',
    note: '对应标题、题材、世界观、人数时长等基础表单。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '承接剧本主档创建，是创作流程的起点。',
      '后续可补基础信息表单、保存校验和创建成功后的跳转。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorScriptCreate');
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="新建剧本页骨架只保留主档创建入口和表单落位，后续填表逻辑可以直接在这一页扩展。"
    page-key="creatorScriptCreate"
    route-hint="/creator/scripts/new"
    title="新建剧本页"
  />
</template>
