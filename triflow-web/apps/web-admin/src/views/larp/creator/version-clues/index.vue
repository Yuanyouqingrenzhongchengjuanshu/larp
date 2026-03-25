<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入 AI 辅助',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/ai-assist`,
    type: 'primary' as const,
  },
  {
    label: '返回剧情编排',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/plot`,
  },
]);

const apiContracts = [
  {
    label: '保存线索定义',
    method: 'PUT' as const,
    path: '/larp/creator/script-versions/{versionId}/clues',
    note: '承接线索标题、揭示阶段、可见性与验证规则。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '定义关键线索、可见性规则和验证条件。',
      '后续可扩展线索状态预览和剧情节点联动面板。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionClues');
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
    description="线索编辑页骨架已固定线索定义的主要保存接口，后续可以直接补线索表格、线索表单与节点联动。"
    page-key="creatorVersionClues"
    route-hint="/creator/script-versions/:versionId/clues"
    title="线索编辑页"
  />
</template>
