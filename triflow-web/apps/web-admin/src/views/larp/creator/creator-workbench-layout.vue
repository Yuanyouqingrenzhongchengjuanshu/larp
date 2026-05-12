<script setup lang="ts">
import { computed, useSlots } from "vue";

import { buildCreatorWorkflowActions } from "./creator-workflow";
import "./creator-theme.css";

interface Props {
  activeKey: string;
  boundaryNote?: string;
  description: string;
  sectionLabel: string;
  title: string;
  versionId: string;
}

const props = withDefaults(defineProps<Props>(), {
  // boundaryNote: '当前优先保证创作主链路可保存、可恢复、可继续流转；增强能力统一标记为“待确认”。',
});

const slots = useSlots();

const actions = computed(() => buildCreatorWorkflowActions(props.versionId));
const hasHeaderActions = computed(() => Boolean(slots["header-actions"]));
</script>

<template>
  <div class="larp-creator-shell mx-auto max-w-7xl p-6">
    <div class="grid gap-6 xl:grid-cols-[240px_1fr]">
      <aside
        data-testid="creator-workbench-nav"
        class="rounded-3xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm xl:sticky xl:top-6 xl:self-start"
      >
        <div class="space-y-2">
          <p
            class="text-xs uppercase tracking-[0.18em] text-[var(--el-text-color-secondary)]"
          >
            版本工作台
          </p>
          <h2 class="text-lg font-semibold text-[var(--el-text-color-primary)]">
            创作主链路导航
          </h2>
          <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
            当前版本：{{ versionId }}
          </p>
        </div>

        <ul class="mt-5 space-y-2">
          <li
            v-for="action in actions"
            :key="action.key"
            :data-current="action.key === activeKey ? 'true' : 'false'"
            :data-testid="`creator-workbench-item-${action.key}`"
          >
            <RouterLink
              :to="action.to"
              :class="[
                'larp-creator-nav-link flex items-center justify-between rounded-2xl px-4 py-3 text-sm font-medium transition',
              ]"
              :data-active="action.key === activeKey ? 'true' : 'false'"
            >
              <span>{{ action.label }}</span>
              <span class="text-xs opacity-75">{{
                action.key === activeKey ? "当前" : "进入"
              }}</span>
            </RouterLink>
          </li>
        </ul>

        <p
          class="larp-creator-note mt-5 rounded-2xl p-4 text-sm leading-6 text-[var(--el-text-color-secondary)]"
        >
          {{ boundaryNote }}
        </p>
      </aside>

      <div class="space-y-6">
        <section
          class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
        >
          <div class="flex flex-wrap items-start justify-between gap-4">
            <div class="space-y-2">
              <p class="text-sm text-[var(--el-text-color-secondary)]">
                {{ sectionLabel }}
              </p>
              <h1
                class="text-2xl font-semibold text-[var(--el-text-color-primary)]"
              >
                {{ title }}
              </h1>
              <p
                class="max-w-3xl text-sm leading-6 text-[var(--el-text-color-secondary)]"
              >
                {{ description }}
              </p>
            </div>
            <div v-if="hasHeaderActions" class="flex flex-wrap gap-3">
              <slot name="header-actions" />
            </div>
          </div>
        </section>

        <slot />
      </div>
    </div>
  </div>
</template>
