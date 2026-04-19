<script lang="ts" setup>
import { VbenSpinner } from '@vben-core/shadcn-ui';

import { useContentSpinner } from './use-content-spinner';

defineOptions({ name: 'LayoutContentSpinner' });

const { spinning } = useContentSpinner();
</script>
<template>
  <VbenSpinner class="larp-route-spinner" :spinning="spinning" />
</template>
