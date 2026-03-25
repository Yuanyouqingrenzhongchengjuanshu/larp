<script setup lang="ts">
import { computed, onMounted } from 'vue';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();

const actions = computed(() => [
  { label: '新建示例剧本', to: '/creator/scripts/new', type: 'primary' as const },
  {
    label: '查看示例剧本总览',
    to: `/creator/scripts/${larpStore.sampleRouteParams.scriptId}`,
  },
]);

const apiContracts = [
  {
    label: '查询我的剧本列表',
    method: 'GET' as const,
    path: '/larp/creator/scripts',
    note: '对应创作台首页列表、筛选与最近编辑信息。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '作为创作主链路入口，承接剧本列表、状态筛选与创建入口。',
      '后续可补最近编辑、草稿状态和搜索条件同步。',
    ],
  },
  {
    title: '状态管理落点',
    items: [
      '当前已在 store 中预留 `creatorScriptFilters` 与 `creatorScripts` 页面状态。',
      '后续直接把分页、筛选与最近进入版本写入 store 即可。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorScripts');
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :api-contracts="apiContracts"
    :sections="sections"
    description="创作台首页骨架已经把剧本列表和新建入口落位，后续可继续挂接主档查询、版本列表和最近编辑。"
    page-key="creatorScripts"
    route-hint="/creator/scripts"
    title="创作台首页"
  />
</template>
