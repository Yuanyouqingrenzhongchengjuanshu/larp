<script setup lang="ts">
import type { LarpPageKey } from '#/store/larp';
import type { RouteLocationRaw } from 'vue-router';

import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import {
  ElButton,
  ElCard,
  ElCol,
  ElDescriptions,
  ElDescriptionsItem,
  ElEmpty,
  ElRow,
  ElSpace,
  ElTag,
} from 'element-plus';

import { useLarpStore } from '#/store/larp';

interface LarpPageAction {
  label: string;
  to: RouteLocationRaw;
  type?: '' | 'danger' | 'info' | 'primary' | 'success' | 'warning';
}

interface LarpPageApiContract {
  label: string;
  method: 'DELETE' | 'GET' | 'POST' | 'PUT';
  path: string;
  note?: string;
}

interface LarpPageSection {
  title: string;
  items: string[];
}

const props = withDefaults(
  defineProps<{
    actions?: LarpPageAction[];
    apiContracts?: LarpPageApiContract[];
    description: string;
    pageKey: LarpPageKey;
    routeHint: string;
    sections?: LarpPageSection[];
    title: string;
  }>(),
  {
    actions: () => [],
    apiContracts: () => [],
    sections: () => [],
  },
);

const larpStore = useLarpStore();
const route = useRoute();
const router = useRouter();

const pageStatus = computed(() => larpStore.pageStatusMap[props.pageKey]);
const routeParams = computed(() =>
  Object.entries(route.params).map(([key, value]) => ({
    key,
    value: Array.isArray(value) ? value.join(', ') : String(value),
  })),
);

function navigate(to: RouteLocationRaw) {
  router.push(to);
}
</script>

<template>
  <div class="space-y-4 p-5 text-[var(--larp-text-primary)]">
    <ElCard shadow="never">
      <div class="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div class="space-y-3">
          <div class="flex flex-wrap items-center gap-3">
            <h2 class="text-xl font-semibold text-[var(--larp-text-primary)]">{{ title }}</h2>
            <ElTag type="success">{{ pageStatus }}</ElTag>
          </div>
          <p class="max-w-4xl text-sm leading-6 text-[var(--el-text-color-secondary)]">
            {{ description }}
          </p>
          <ElSpace wrap>
            <ElTag effect="plain" type="info">Route: {{ routeHint }}</ElTag>
            <ElTag effect="plain">
              已访问: {{ larpStore.visitedPageKeys.includes(pageKey) ? 'YES' : 'NO' }}
            </ElTag>
          </ElSpace>
        </div>
        <ElSpace wrap>
          <ElButton
            v-for="action in actions"
            :key="action.label"
            :type="action.type || 'default'"
            @click="navigate(action.to)"
          >
            {{ action.label }}
          </ElButton>
        </ElSpace>
      </div>
    </ElCard>

    <ElRow :gutter="16">
      <ElCol :lg="12" :span="24">
        <ElCard header="接口落点" shadow="never">
          <template v-if="apiContracts.length > 0">
            <div
              v-for="apiContract in apiContracts"
              :key="`${apiContract.method}-${apiContract.path}`"
              class="mb-3 rounded-lg border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-3 last:mb-0"
            >
              <div class="mb-2 flex flex-wrap items-center gap-2">
                <ElTag size="small">{{ apiContract.method }}</ElTag>
                <span class="font-medium">{{ apiContract.label }}</span>
              </div>
              <div class="font-mono text-xs leading-5 text-[var(--el-text-color-secondary)]">
                {{ apiContract.path }}
              </div>
              <div
                v-if="apiContract.note"
                class="mt-2 text-xs text-[var(--el-text-color-secondary)]"
              >
                {{ apiContract.note }}
              </div>
            </div>
          </template>
          <ElEmpty v-else description="当前页暂无直接业务 API 占位。" />
        </ElCard>
      </ElCol>
      <ElCol :lg="12" :span="24">
        <ElCard header="路由参数" shadow="never">
          <ElDescriptions
            v-if="routeParams.length > 0"
            :column="1"
            border
            size="small"
          >
            <ElDescriptionsItem
              v-for="param in routeParams"
              :key="param.key"
              :label="param.key"
            >
              {{ param.value }}
            </ElDescriptionsItem>
          </ElDescriptions>
          <ElDescriptions v-else :column="1" border size="small">
            <ElDescriptionsItem label="说明">
              当前路由无动态参数，可直接作为骨架入口页。
            </ElDescriptionsItem>
          </ElDescriptions>
        </ElCard>
      </ElCol>
    </ElRow>

    <ElRow :gutter="16">
      <ElCol
        v-for="section in sections"
        :key="section.title"
        :lg="12"
        :span="24"
      >
        <ElCard :header="section.title" shadow="never">
          <ul class="list-disc space-y-2 pl-5 text-sm leading-6 text-[var(--el-text-color-regular)]">
            <li v-for="item in section.items" :key="item">
              {{ item }}
            </li>
          </ul>
        </ElCard>
      </ElCol>
    </ElRow>
  </div>
</template>
