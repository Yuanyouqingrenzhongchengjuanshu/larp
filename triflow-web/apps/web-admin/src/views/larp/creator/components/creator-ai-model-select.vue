<script setup lang="ts">
import type { AiModelConfigVO } from '#/api/larp/creator';

import { computed, onMounted, ref, watch } from 'vue';

import { ElMessage } from 'element-plus';

import {
  getAiModelConfigs,
  setDefaultAiModelConfig,
  useSystemDefaultAiModel,
} from '#/api/larp/creator';

interface Props {
  modelValue?: string;
}

const props = withDefaults(defineProps<Props>(), {
  modelValue: '',
});

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void;
}>();

const loading = ref(false);
const saving = ref(false);
const configs = ref<AiModelConfigVO[]>([]);
const selectedModelConfigId = ref(props.modelValue);

const enabledConfigs = computed(() =>
  configs.value.filter((item) => item.enabled),
);
const currentLabel = computed(() => {
  if (!selectedModelConfigId.value) {
    return '系统内置模型';
  }
  return (
    enabledConfigs.value.find((item) => item.id === selectedModelConfigId.value)
      ?.displayName ?? '系统内置模型'
  );
});

watch(
  () => props.modelValue,
  (value) => {
    selectedModelConfigId.value = value || '';
  },
);

watch(selectedModelConfigId, (value) => {
  emit('update:modelValue', value || '');
});

async function loadConfigs() {
  loading.value = true;
  try {
    configs.value = await getAiModelConfigs();
    const defaultConfig = configs.value.find(
      (item) => item.isDefault && item.enabled,
    );
    if (!selectedModelConfigId.value && defaultConfig) {
      selectedModelConfigId.value = defaultConfig.id;
    }
  } catch {
    configs.value = [];
  } finally {
    loading.value = false;
  }
}

async function handleSaveDefault() {
  saving.value = true;
  try {
    await (selectedModelConfigId.value
      ? setDefaultAiModelConfig(selectedModelConfigId.value)
      : useSystemDefaultAiModel());
    ElMessage.success('AI 模型偏好已保存');
    await loadConfigs();
  } catch {
    ElMessage.error('AI 模型偏好保存失败');
  } finally {
    saving.value = false;
  }
}

onMounted(() => {
  void loadConfigs();
});
</script>

<template>
  <div
    data-testid="creator-ai-model-select"
    class="rounded-2xl border border-[var(--el-border-color)] bg-[var(--el-fill-color-extra-light)] p-4"
  >
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div>
        <p class="text-sm font-medium">AI 模型</p>
        <p class="mt-1 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          当前使用：{{ currentLabel }}。未配置自定义模型时自动使用系统内置模型。
        </p>
      </div>
      <button
        data-testid="save-ai-model-preference"
        :disabled="saving"
        class="rounded-full border border-[var(--el-border-color)] bg-white px-4 py-2 text-sm disabled:opacity-60"
        type="button"
        @click="handleSaveDefault"
      >
        {{ saving ? '保存中...' : '保存偏好' }}
      </button>
    </div>

    <select
      data-testid="creator-ai-model-select-input"
      v-model="selectedModelConfigId"
      :disabled="loading"
      class="mt-3 w-full rounded-xl border border-[var(--el-border-color)] bg-white px-4 py-3 text-sm outline-none"
    >
      <option value="">系统内置模型</option>
      <option
        v-for="config in enabledConfigs"
        :key="config.id"
        :value="config.id"
      >
        {{ config.displayName }} / {{ config.modelName }}
      </option>
    </select>
  </div>
</template>
