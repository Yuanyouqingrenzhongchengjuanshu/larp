<script lang="ts" setup>
import { computed } from 'vue';

import { AuthPageLayout } from '@vben/layouts';
import { preferences } from '@vben/preferences';

import {
  LARP_AUTH_PAGE_DESCRIPTION,
  LARP_AUTH_PAGE_TITLE,
} from '#/larp/branding';

const appName = computed(() => preferences.app.name);
const logo = computed(() => preferences.logo.source);
const logoDark = computed(() => preferences.logo.sourceDark);
</script>

<template>
  <AuthPageLayout
    :app-name="appName"
    :logo="logo"
    :logo-dark="logoDark"
    :page-description="LARP_AUTH_PAGE_DESCRIPTION"
    :page-title="LARP_AUTH_PAGE_TITLE"
    slogan-image="/logo.svg"
  >
    <!-- 自定义工具栏 -->
    <!-- <template #toolbar></template> -->
  </AuthPageLayout>
</template>
