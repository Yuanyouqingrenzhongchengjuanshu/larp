<script setup lang="ts">
import { computed, onMounted } from 'vue';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../components/larp-page-shell.vue';

const larpStore = useLarpStore();

const actions = computed(() => [
  { label: '进入玩家大厅', to: '/player/lobby', type: 'primary' as const },
  { label: '进入创作台', to: '/creator/scripts' },
  { label: '进入审核队列', to: '/admin/review-queue' },
]);

const sections = [
  {
    title: '页面职责',
    items: [
      '承接平台级导航，把玩家、创作者、管理员三条主链路汇总到同一入口。',
      '保留项目说明、国风定位、主功能概览等后续内容填充位。',
    ],
  },
  {
    title: '后续填充',
    items: [
      '补品牌介绍、角色入口卡片和登录态分流逻辑。',
      '待确认是否覆盖文档里的站点根路径 `/`，当前先放在 `/larp/home` 以兼容现有应用首页。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('larpHome');
});
</script>

<template>
  <LarpPageShell
    :actions="actions"
    :sections="sections"
    description="平台首页骨架用于承接剧本杀 MVP 的统一入口，当前以信息架构和跳转占位为主，不覆盖现有系统登录与默认首页。"
    page-key="larpHome"
    route-hint="/larp/home"
    title="沉浸式国风剧本杀平台首页"
  />
</template>
