<script setup lang="ts">
import { computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';

import { useLarpStore } from '#/store/larp';

import LarpPageShell from '../../components/larp-page-shell.vue';

const larpStore = useLarpStore();
const route = useRoute();

const actions = computed(() => [
  {
    label: '进入剧情编排',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/plot`,
    type: 'primary' as const,
  },
  {
    label: '进入 AI 辅助',
    to: `/creator/script-versions/${larpStore.sampleRouteParams.versionId}/ai-assist`,
  },
]);

const apiContracts = [
  {
    label: '保存角色设定',
    method: 'PUT' as const,
    path: '/larp/creator/script-versions/{versionId}/roles',
    note: '负责玩家角色与 AI NPC 角色设定的保存。',
  },
];

const sections = [
  {
    title: '页面职责',
    items: [
      '编辑玩家角色与 AI NPC 的公开设定、私密设定、语言风格和目标禁忌。',
      '后续可补角色列表、表单分栏和草稿保存提示。',
    ],
  },
];

onMounted(() => {
  larpStore.markVisited('creatorVersionRoles');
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
    description="角色编辑页骨架已经把玩家角色和 AI NPC 的设定落点分开，后续只需继续补表单与校验。"
    page-key="creatorVersionRoles"
    route-hint="/creator/script-versions/:versionId/roles"
    title="角色编辑页"
  />
</template>
