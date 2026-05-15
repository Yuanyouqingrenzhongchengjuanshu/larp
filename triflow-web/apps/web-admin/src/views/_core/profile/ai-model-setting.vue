<script setup lang="ts">
import type { AiModelConfigSaveDTO, AiModelConfigVO } from '#/api/larp/creator';

import { computed, onMounted, reactive, ref } from 'vue';

import { ElMessage, ElMessageBox } from 'element-plus';

import {
  deleteAiModelConfig,
  getAiModelConfigs,
  saveAiModelConfig,
  setDefaultAiModelConfig,
  useSystemDefaultAiModel,
} from '#/api/larp/creator';

const configs = ref<AiModelConfigVO[]>([]);
const loading = ref(false);
const saving = ref(false);

const form = reactive<AiModelConfigSaveDTO>({
  displayName: '',
  provider: 'custom-openai',
  baseUrl: '',
  apiKey: '',
  modelName: '',
  temperature: 0.2,
  timeoutSeconds: 60,
  enabled: true,
  isDefault: false,
});

const isEditing = computed(() => Boolean(form.id));

function resetForm() {
  form.id = undefined;
  form.displayName = '';
  form.provider = 'custom-openai';
  form.baseUrl = '';
  form.apiKey = '';
  form.modelName = '';
  form.temperature = 0.2;
  form.timeoutSeconds = 60;
  form.enabled = true;
  form.isDefault = false;
}

async function loadConfigs() {
  loading.value = true;
  try {
    configs.value = await getAiModelConfigs();
  } finally {
    loading.value = false;
  }
}

function editConfig(config: AiModelConfigVO) {
  form.id = config.id;
  form.displayName = config.displayName;
  form.provider = config.provider;
  form.baseUrl = config.baseUrl;
  form.apiKey = '';
  form.modelName = config.modelName;
  form.temperature = config.temperature ?? 0.2;
  form.timeoutSeconds = config.timeoutSeconds ?? 60;
  form.enabled = config.enabled;
  form.isDefault = config.isDefault;
}

function validateForm() {
  if (!form.displayName.trim()) {
    throw new Error('请填写配置名称');
  }
  if (!form.provider.trim()) {
    throw new Error('请填写提供商代码');
  }
  if (!form.baseUrl.trim()) {
    throw new Error('请填写接口地址');
  }
  if (!form.id && !form.apiKey?.trim()) {
    throw new Error('新增配置时必须填写 API Key');
  }
  if (!form.modelName.trim()) {
    throw new Error('请填写模型名称');
  }
}

async function handleSubmit() {
  try {
    validateForm();
    saving.value = true;
    await saveAiModelConfig({
      id: form.id,
      displayName: form.displayName.trim(),
      provider: form.provider.trim(),
      baseUrl: form.baseUrl.trim(),
      apiKey: form.apiKey?.trim() || undefined,
      modelName: form.modelName.trim(),
      temperature: Number(form.temperature ?? 0.2),
      timeoutSeconds: Number(form.timeoutSeconds ?? 60),
      enabled: form.enabled,
      isDefault: form.isDefault,
    });
    ElMessage.success('模型配置已保存');
    resetForm();
    await loadConfigs();
  } catch (error) {
    ElMessage.error(
      error instanceof Error ? error.message : '模型配置保存失败',
    );
  } finally {
    saving.value = false;
  }
}

async function handleSetDefault(config: AiModelConfigVO) {
  try {
    await setDefaultAiModelConfig(config.id);
    ElMessage.success('默认模型已更新');
    await loadConfigs();
  } catch {
    ElMessage.error('默认模型设置失败');
  }
}

async function handleUseSystemDefault() {
  try {
    await useSystemDefaultAiModel();
    ElMessage.success('已切换为系统内置模型');
    await loadConfigs();
  } catch {
    ElMessage.error('切换失败');
  }
}

async function handleDelete(config: AiModelConfigVO) {
  try {
    await ElMessageBox.confirm(
      `确认删除模型配置“${config.displayName}”？`,
      '删除确认',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    );
    await deleteAiModelConfig(config.id);
    ElMessage.success('模型配置已删除');
    if (form.id === config.id) {
      resetForm();
    }
    await loadConfigs();
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('模型配置删除失败');
    }
  }
}

onMounted(() => {
  void loadConfigs();
});
</script>

<template>
  <div class="space-y-6">
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h2 class="text-lg font-semibold">AI 模型配置</h2>
          <!-- <p
            class="mt-2 text-sm leading-6 text-[var(--el-text-color-secondary)]"
          >
            自定义模型仅当前登录用户可见。创作工具未选择自定义模型时，会自动使用系统内置模型配置。
          </p> -->
        </div>
        <button
          class="rounded-full border border-[var(--el-border-color)] px-4 py-2 text-sm"
          type="button"
          @click="handleUseSystemDefault"
        >
          使用系统内置模型
        </button>
      </div>

      <div class="mt-5 grid gap-4 md:grid-cols-2">
        <label class="space-y-2">
          <span class="text-sm font-medium">配置名称</span>
          <input
            v-model="form.displayName"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="如：我的通义兼容接口"
            type="text"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">提供商代码</span>
          <input
            v-model="form.provider"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="custom-openai"
            type="text"
          />
        </label>
        <label class="space-y-2 md:col-span-2">
          <span class="text-sm font-medium">接口地址</span>
          <input
            v-model="form.baseUrl"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="https://example.com/v1"
            type="text"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">API Key</span>
          <input
            v-model="form.apiKey"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            :placeholder="isEditing ? '留空则沿用原 Key' : '请输入 API Key'"
            type="password"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">模型名称</span>
          <input
            v-model="form.modelName"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="qwen-plus / deepseek-chat / gpt-4o-mini"
            type="text"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">温度参数</span>
          <input
            v-model.number="form.temperature"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            max="2"
            min="0"
            step="0.1"
            type="number"
          />
        </label>
        <label class="space-y-2">
          <span class="text-sm font-medium">超时时间（秒）</span>
          <input
            v-model.number="form.timeoutSeconds"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            min="5"
            step="5"
            type="number"
          />
        </label>
      </div>

      <div class="mt-4 flex flex-wrap gap-4">
        <label class="flex items-center gap-2 text-sm">
          <input v-model="form.enabled" type="checkbox" />
          启用
        </label>
        <label class="flex items-center gap-2 text-sm">
          <input v-model="form.isDefault" type="checkbox" />
          保存为默认模型
        </label>
      </div>

      <div class="mt-5 flex justify-end gap-3">
        <button
          class="rounded-full border border-[var(--el-border-color)] px-5 py-2 text-sm"
          type="button"
          @click="resetForm"
        >
          清空
        </button>
        <button
          :disabled="saving"
          class="rounded-full bg-[var(--el-color-primary)] px-5 py-2 text-sm text-white disabled:opacity-60"
          type="button"
          @click="handleSubmit"
        >
          {{ saving ? '保存中...' : '保存模型配置' }}
        </button>
      </div>
    </section>

    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <h3 class="text-base font-semibold">我的模型</h3>
      <div
        v-if="loading"
        class="mt-4 text-sm text-[var(--el-text-color-secondary)]"
      >
        加载中...
      </div>
      <div
        v-else-if="configs.length === 0"
        class="mt-4 rounded-2xl bg-[var(--el-fill-color-light)] p-4 text-sm text-[var(--el-text-color-secondary)]"
      >
        当前没有自定义模型，创作工具会使用系统内置模型。
      </div>
      <div v-else class="mt-4 grid gap-4 lg:grid-cols-2">
        <article
          v-for="config in configs"
          :key="config.id"
          class="rounded-2xl border border-[var(--el-border-color)] p-4"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h4 class="font-medium">{{ config.displayName }}</h4>
              <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
                {{ config.provider }} / {{ config.modelName }}
              </p>
            </div>
            <span
              class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1 text-xs"
            >
              {{ config.isDefault ? '默认' : config.enabled ? '启用' : '停用' }}
            </span>
          </div>
          <p
            class="mt-3 break-all text-sm text-[var(--el-text-color-secondary)]"
          >
            {{ config.baseUrl }}
          </p>
          <p class="mt-2 text-sm text-[var(--el-text-color-secondary)]">
            Key：{{ config.apiKeyMasked || '未显示' }}
          </p>
          <div class="mt-4 flex flex-wrap justify-end gap-2">
            <button
              class="rounded-full border border-[var(--el-border-color)] px-3 py-1.5 text-sm"
              type="button"
              @click="editConfig(config)"
            >
              编辑
            </button>
            <button
              :disabled="!config.enabled"
              class="rounded-full border border-[var(--el-border-color)] px-3 py-1.5 text-sm disabled:opacity-50"
              type="button"
              @click="handleSetDefault(config)"
            >
              设为默认
            </button>
            <button
              class="rounded-full border border-[var(--el-color-danger-light-5)] px-3 py-1.5 text-sm text-[var(--el-color-danger)]"
              type="button"
              @click="handleDelete(config)"
            >
              删除
            </button>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>
