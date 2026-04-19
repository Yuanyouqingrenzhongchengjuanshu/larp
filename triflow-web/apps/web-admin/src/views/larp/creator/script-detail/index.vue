<script setup lang="ts">
import type { CreatorScriptDetail } from '#/api/larp/types';

import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { createCreatorVersion, getCreatorScriptDetail } from '#/api/larp/creator';
import { useLarpStore } from '#/store/larp';
import '../creator-theme.css';
import { getCreatorDraftRoute } from '../creator-workflow';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const scriptId = computed(() =>
  String(route.params.scriptId ?? larpStore.currentContext.scriptId ?? larpStore.sampleRouteParams.scriptId),
);

const detail = ref<CreatorScriptDetail | null>(null);
const loading = ref(false);
const creatingVersion = ref(false);
const errorMessage = ref('');

async function loadDetail() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('creatorScriptDetail', 'LOADING');

  try {
    detail.value = await getCreatorScriptDetail(scriptId.value);
    larpStore.updateCurrentContext({
      scriptId: String(detail.value.scriptId),
      versionId: String(detail.value.currentEditableVersionId ?? ''),
    });
    larpStore.setPageStatus('creatorScriptDetail', 'READY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '剧本详情加载失败，请稍后重试。';
    larpStore.setPageStatus('creatorScriptDetail', 'ERROR');
  } finally {
    loading.value = false;
  }
}

async function handleCreateVersion() {
  creatingVersion.value = true;
  errorMessage.value = '';

  try {
    const result = await createCreatorVersion(scriptId.value, {});
    const versionId = String(
      typeof result === 'string' || typeof result === 'number'
        ? result
        : result.versionId,
    );
    larpStore.updateCurrentContext({ scriptId: scriptId.value, versionId });
    await router.push(`/creator/script-versions/${versionId}/overview`);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '新版本创建失败，请稍后重试。';
  } finally {
    creatingVersion.value = false;
  }
}

function handleContinueCurrentDraft() {
  const currentVersionId = detail.value?.currentEditableVersionId;
  if (!currentVersionId) {
    return;
  }
  larpStore.updateCurrentContext({
    scriptId: scriptId.value,
    versionId: String(currentVersionId),
  });
  void router.push(
    getCreatorDraftRoute({
      scriptId: scriptId.value,
      versionId: String(currentVersionId),
    }),
  );
}

function handleOpenVersion(versionId: string) {
  larpStore.updateCurrentContext({ scriptId: scriptId.value, versionId });
  void router.push(`/creator/script-versions/${versionId}/overview`);
}

function handleBack() {
  void router.push('/creator/scripts');
}

onMounted(async () => {
  larpStore.markVisited('creatorScriptDetail');
  await loadDetail();
});
</script>

<template>
  <div class="larp-creator-shell mx-auto max-w-6xl space-y-6 p-6">
    <section class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="space-y-2">
          <p class="text-sm text-[var(--el-text-color-secondary)]">版本历史与高级管理</p>
          <h1 data-testid="script-detail-title" class="text-2xl font-semibold">{{ detail?.title || '剧本历史与高级管理' }}</h1>
          <p class="max-w-3xl text-sm leading-6 text-[var(--el-text-color-secondary)]">
            {{ detail?.summary || '这里保留剧本主档、版本列表与创建新版本能力，不再作为创作主链路的默认入口。' }}
          </p>
        </div>
        <div class="flex flex-wrap gap-3">
          <button
            v-if="detail?.currentEditableVersionId"
            data-testid="continue-current-draft"
            class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
            type="button"
            @click="handleContinueCurrentDraft"
          >
            继续当前草稿
          </button>
          <button
            class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm"
            type="button"
            @click="handleBack"
          >
            返回创作台
          </button>
          <button
            data-testid="create-version"
            :disabled="creatingVersion"
            class="larp-creator-btn-primary rounded-full px-5 py-3 text-sm font-medium disabled:opacity-60"
            type="button"
            @click="handleCreateVersion"
          >
            {{ creatingVersion ? '创建中...' : '创建新版本' }}
          </button>
        </div>
      </div>
    </section>

    <section
      v-if="errorMessage"
      class="rounded-2xl border border-[var(--el-color-danger-light-5)] bg-[var(--el-color-danger-light-9)] p-5 text-sm text-[var(--el-color-danger)]"
    >
      {{ errorMessage }}
    </section>

    <section
      class="grid gap-4 md:grid-cols-4"
    >
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm">
        <p class="text-sm text-[var(--el-text-color-secondary)]">题材</p>
        <p class="mt-3 text-base font-medium">{{ detail?.theme || '待确认' }}</p>
      </article>
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm">
        <p class="text-sm text-[var(--el-text-color-secondary)]">世界观</p>
        <p class="mt-3 text-base font-medium">{{ detail?.worldType || '待确认' }}</p>
      </article>
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm">
        <p class="text-sm text-[var(--el-text-color-secondary)]">状态</p>
        <p class="mt-3 text-base font-medium">{{ detail?.status || '待确认' }}</p>
      </article>
      <article class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm">
        <p class="text-sm text-[var(--el-text-color-secondary)]">当前可编辑版本</p>
        <p class="mt-3 text-base font-medium">{{ detail?.currentEditableVersionId || '待确认' }}</p>
      </article>
    </section>

    <section class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm">
      <div class="flex items-center justify-between gap-4">
        <div>
          <h2 class="text-lg font-medium">版本列表</h2>
          <p class="mt-1 text-sm text-[var(--el-text-color-secondary)]">
            从这里查看历史版本、创建新版本，或返回当前工作台继续执行 AI 草稿生成与可视化脚本编排。
          </p>
        </div>
        <button
          class="larp-creator-btn-secondary rounded-full px-4 py-2 text-sm"
          type="button"
          @click="loadDetail"
        >
          刷新详情
        </button>
      </div>

      <div class="mt-6 space-y-4">
        <article
          v-for="version in detail?.versions || []"
          :key="version.versionId"
          class="rounded-2xl border border-[var(--el-border-color)] p-5"
        >
          <div class="flex flex-wrap items-center justify-between gap-4">
            <div class="space-y-2">
              <div class="flex flex-wrap gap-2 text-xs">
                <span class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1">{{ version.versionNo }}</span>
                <span class="rounded-full bg-[var(--el-color-success-light-9)] px-3 py-1 text-[var(--el-color-success)]">
                  {{ version.releaseStatus }}
                </span>
              </div>
              <p class="text-sm text-[var(--el-text-color-secondary)]">
                最近更新：{{ version.updatedAt }}
              </p>
            </div>
            <button
              :data-testid="`open-version-${version.versionId}`"
              class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
              type="button"
              @click="handleOpenVersion(String(version.versionId))"
            >
              进入工作台
            </button>
          </div>
        </article>

        <article
          v-if="!loading && !(detail?.versions?.length)"
          class="larp-creator-empty rounded-2xl p-8 text-center text-sm text-[var(--el-text-color-secondary)]"
        >
          当前没有版本记录，可直接创建一个新版本进入创作工作台。
        </article>
      </div>
    </section>
  </div>
</template>
