<script lang="ts" setup>
import { useElementPlusDesignTokens } from '@vben/hooks';

import { ElConfigProvider } from 'element-plus';
import { onBeforeUnmount, onMounted } from 'vue';

import { elementLocale } from '#/locales';
import '#/views/larp/creator/creator-theme.css';

defineOptions({ name: 'App' });

useElementPlusDesignTokens();

function syncGlobalLarpThemeClass(enabled: boolean) {
  document.documentElement.classList.toggle('larp-creator-theme', enabled);
  document.body.classList.toggle('larp-creator-theme', enabled);
}

if (typeof document !== 'undefined') {
  syncGlobalLarpThemeClass(true);
}

onMounted(() => {
  syncGlobalLarpThemeClass(true);
});

onBeforeUnmount(() => {
  syncGlobalLarpThemeClass(false);
});
</script>

<template>
  <ElConfigProvider :locale="elementLocale">
    <RouterView />
  </ElConfigProvider>
</template>
