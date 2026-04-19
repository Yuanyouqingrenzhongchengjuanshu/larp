<script setup lang="ts">
interface Props {
  description: string;
  errorMessage?: string;
  generateLabel: string;
  generateTestId: string;
  instruction: string;
  instructionPlaceholder: string;
  instructionTestId: string;
  loading: boolean;
  loadingLabel?: string;
  panelTestId: string;
  title: string;
  visible: boolean;
}

const props = withDefaults(defineProps<Props>(), {
  errorMessage: '',
  loadingLabel: '生成中...',
});

const emit = defineEmits<{
  (event: 'close'): void;
  (event: 'generate'): void;
  (event: 'update:instruction', value: string): void;
}>();

function handleInstructionInput(event: Event) {
  const target = event.target as HTMLTextAreaElement | null;
  emit('update:instruction', target?.value ?? '');
}
</script>

<template>
  <Transition name="creator-ai-inline">
    <section
      v-if="visible"
      :data-testid="panelTestId"
      class="mt-4 rounded-2xl border border-[var(--el-color-warning-light-5)] bg-[var(--el-color-warning-light-9)] p-5"
    >
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div class="space-y-2">
          <h3 class="text-base font-medium">{{ title }}</h3>
          <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
            {{ description }}
          </p>
        </div>
        <button
          class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
          type="button"
          @click="emit('close')"
        >
          收起工具
        </button>
      </div>

      <label class="mt-4 block space-y-2">
        <span class="text-sm font-medium">补充说明</span>
        <textarea
          :data-testid="instructionTestId"
          :value="instruction"
          class="min-h-24 w-full rounded-2xl border border-[var(--el-border-color)] bg-white px-4 py-3 outline-none"
          :placeholder="instructionPlaceholder"
          @input="handleInstructionInput"
        />
      </label>

      <div class="mt-4 flex justify-end">
        <button
          :data-testid="generateTestId"
          :disabled="loading"
          class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium disabled:opacity-60"
          type="button"
          @click="emit('generate')"
        >
          {{ loading ? loadingLabel : generateLabel }}
        </button>
      </div>

      <p
        v-if="props.errorMessage"
        class="mt-4 text-sm text-[var(--el-color-danger)]"
      >
        {{ props.errorMessage }}
      </p>

      <slot />
    </section>
  </Transition>
</template>

<style scoped>
.creator-ai-inline-enter-active,
.creator-ai-inline-leave-active {
  overflow: hidden;
  transition:
    opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    max-height 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    margin 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}

.creator-ai-inline-enter-from,
.creator-ai-inline-leave-to {
  margin-top: 0;
  max-height: 0;
  opacity: 0;
  transform: translateY(-6px);
}

.creator-ai-inline-enter-to,
.creator-ai-inline-leave-from {
  margin-top: 1rem;
  max-height: 1200px;
  opacity: 1;
  transform: translateY(0);
}
</style>
