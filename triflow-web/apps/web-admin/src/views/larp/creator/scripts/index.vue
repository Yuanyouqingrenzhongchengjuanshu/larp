<script setup lang="ts">
import type { CreatorScriptCard } from "#/api/larp/types";

import { computed, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";

import { getCreatorScriptPage } from "#/api/larp/creator";
import { useLarpStore } from "#/store/larp";
import "../creator-theme.css";
import { getCreatorDraftRoute } from "../creator-workflow";

const PAGE_SIZE = 10;

const router = useRouter();
const larpStore = useLarpStore();

const filters = reactive({
  keyword: larpStore.creatorScriptFilters.keyword ?? "",
});

const scripts = ref<CreatorScriptCard[]>([]);
const allScripts = ref<CreatorScriptCard[]>([]);
const total = ref(0);
const loading = ref(false);
const errorMessage = ref("");
const visiblePageCount = ref(1);

const draftCount = computed(
  () => allScripts.value.filter((item) => item.status === "DRAFT").length
);
const latestDraft = computed(() => {
  const drafts = allScripts.value
    .filter((item) => item.status === "DRAFT" && item.latestVersionId)
    .sort(
      (left, right) =>
        parseUpdatedAt(right.updatedAt) - parseUpdatedAt(left.updatedAt)
    );

  return drafts[0];
});
const hasMoreScripts = computed(
  () => scripts.value.length < allScripts.value.length
);

function parseUpdatedAt(value: string) {
  const time = new Date(value).getTime();
  return Number.isNaN(time) ? 0 : time;
}

function updateVisibleScripts() {
  scripts.value = allScripts.value.slice(0, visiblePageCount.value * PAGE_SIZE);
}

async function loadAllScripts(
  keyword?: string,
  firstPageItems: CreatorScriptCard[] = [],
  expectedTotal = 0
) {
  const mergedItems = [...firstPageItems];
  let pageNum = 2;

  while (mergedItems.length < expectedTotal) {
    const response = await getCreatorScriptPage({
      pageNum,
      pageSize: PAGE_SIZE,
      keyword,
    });
    const nextItems = response.items ?? [];

    if (!nextItems.length) {
      break;
    }

    mergedItems.push(...nextItems);
    pageNum += 1;
  }

  allScripts.value = mergedItems;
  updateVisibleScripts();
}

async function loadScripts() {
  loading.value = true;
  errorMessage.value = "";
  larpStore.setPageStatus("creatorScripts", "LOADING");
  visiblePageCount.value = 1;

  try {
    const keyword = filters.keyword.trim() || undefined;
    const response = await getCreatorScriptPage({
      pageNum: 1,
      pageSize: PAGE_SIZE,
      keyword,
    });
    const firstPageItems = response.items ?? [];

    scripts.value = firstPageItems;
    allScripts.value = firstPageItems;
    total.value = response.total ?? 0;
    await loadAllScripts(keyword, firstPageItems, total.value);
    larpStore.creatorScriptFilters.keyword = keyword;
    larpStore.setPageStatus(
      "creatorScripts",
      scripts.value.length ? "READY" : "EMPTY"
    );
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : "剧本列表加载失败，请稍后重试。";
    larpStore.setPageStatus("creatorScripts", "ERROR");
  } finally {
    loading.value = false;
  }
}

function handleOpenScript(scriptId: string) {
  larpStore.updateCurrentContext({ scriptId });
  void router.push(`/creator/scripts/${scriptId}`);
}

function handleContinueDraft(script: CreatorScriptCard) {
  larpStore.updateCurrentContext({
    scriptId: String(script.scriptId),
    versionId: script.latestVersionId ? String(script.latestVersionId) : "",
  });
  void router.push(
    getCreatorDraftRoute({
      scriptId: String(script.scriptId),
      versionId: script.latestVersionId
        ? String(script.latestVersionId)
        : undefined,
    })
  );
}

function handleCreateScript() {
  void router.push("/creator/scripts/new");
}

function handleLoadMoreScripts() {
  visiblePageCount.value += 1;
  updateVisibleScripts();
}

onMounted(async () => {
  larpStore.markVisited("creatorScripts");
  await loadScripts();
});
</script>

<template>
  <div class="larp-creator-shell mx-auto max-w-6xl space-y-6 p-6">
    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="flex flex-wrap items-start justify-between gap-4">
        <div class="space-y-2">
          <p class="text-sm text-[var(--el-text-color-secondary)]">
            创作台入口
          </p>
          <h1
            class="text-2xl font-semibold text-[var(--el-text-color-primary)]"
          >
            创作台首页
          </h1>
          <p
            class="max-w-3xl text-sm leading-6 text-[var(--el-text-color-secondary)]"
          >
            这里承接创作者主链路入口：直接进入当前工作台继续草稿，或新建剧本进入
            AI 草稿与可视化脚本编排流程。
          </p>
          <p class="text-sm leading-6 text-[var(--el-text-color-secondary)]">
            当前默认仅展示你创建的剧本；管理员账号可查看全量剧本。
          </p>
        </div>
        <div class="flex flex-wrap gap-3">
          <button
            v-if="latestDraft"
            data-testid="continue-latest-draft"
            class="larp-creator-btn-accent rounded-full px-5 py-3 text-sm font-medium"
            type="button"
            @click="handleContinueDraft(latestDraft)"
          >
            继续最近草稿
          </button>
          <button
            class="larp-creator-btn-primary rounded-full px-5 py-3 text-sm font-medium"
            type="button"
            @click="handleCreateScript"
          >
            新建剧本
          </button>
        </div>
      </div>
    </section>

    <section class="grid gap-4 md:grid-cols-3">
      <article
        class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
      >
        <p class="text-sm text-[var(--el-text-color-secondary)]">我的剧本</p>
        <p class="mt-3 text-3xl font-semibold">{{ total }}</p>
      </article>
      <article
        class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
      >
        <p class="text-sm text-[var(--el-text-color-secondary)]">草稿数</p>
        <p class="mt-3 text-3xl font-semibold">{{ draftCount }}</p>
      </article>
      <article
        class="rounded-2xl border border-[var(--el-border-color)] bg-white p-5 shadow-sm"
      >
        <!-- <p class="text-sm text-[var(--el-text-color-secondary)]">本轮范围</p>
        <p class="mt-3 text-sm leading-6 text-[var(--el-text-color-secondary)]">
          优先完成设定输入、AI 草稿、可视化编辑和保存演示，不扩展多模态与协同编辑。
        </p> -->
        <p
          v-if="latestDraft"
          class="mt-3 text-sm leading-6 text-[var(--el-text-color-secondary)]"
        >
          最近草稿：{{ latestDraft.title }}，可从首页直接继续编辑。
        </p>
      </article>
    </section>

    <section
      class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
    >
      <div class="flex flex-wrap items-end gap-4">
        <label class="min-w-72 flex-1 space-y-2">
          <span class="text-sm font-medium">搜索剧本</span>
          <input
            v-model="filters.keyword"
            class="w-full rounded-xl border border-[var(--el-border-color)] px-4 py-3 outline-none"
            placeholder="输入剧本标题或题材"
            type="text"
            @keyup.enter="loadScripts"
          />
        </label>
        <button
          class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm"
          type="button"
          @click="loadScripts"
        >
          刷新列表
        </button>
      </div>
    </section>

    <section
      v-if="errorMessage"
      class="rounded-2xl border border-[var(--el-color-danger-light-5)] bg-[var(--el-color-danger-light-9)] p-5 text-sm text-[var(--el-color-danger)]"
    >
      {{ errorMessage }}
    </section>

    <section v-else class="space-y-4">
      <article
        v-for="script in scripts"
        :key="script.scriptId"
        class="rounded-2xl border border-[var(--el-border-color)] bg-white p-6 shadow-sm"
      >
        <div class="flex flex-wrap items-start justify-between gap-4">
          <div class="space-y-2">
            <div class="flex flex-wrap gap-2 text-xs">
              <span
                class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1"
                >{{ script.theme }}</span
              >
              <span
                class="rounded-full bg-[var(--el-fill-color-light)] px-3 py-1"
                >{{ script.worldType }}</span
              >
              <span
                class="rounded-full bg-[var(--el-color-success-light-9)] px-3 py-1 text-[var(--el-color-success)]"
              >
                {{ script.status }}
              </span>
            </div>
            <h2 class="text-xl font-semibold">{{ script.title }}</h2>
            <p class="text-sm text-[var(--el-text-color-secondary)]">
              最近更新：{{ script.updatedAt }}
            </p>
          </div>
          <div class="flex flex-wrap gap-3">
            <button
              v-if="script.latestVersionId"
              :data-testid="`open-workbench-${script.scriptId}`"
              class="larp-creator-btn-primary rounded-full px-5 py-3 text-sm font-medium"
              type="button"
              @click="handleContinueDraft(script)"
            >
              进入工作台
            </button>
            <button
              :data-testid="`open-script-${script.scriptId}`"
              class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm font-medium"
              type="button"
              @click="handleOpenScript(String(script.scriptId))"
            >
              历史与高级管理
            </button>
          </div>
        </div>
      </article>

      <article
        v-if="!loading && !scripts.length"
        class="larp-creator-empty rounded-2xl p-8 text-center text-sm text-[var(--el-text-color-secondary)]"
      >
        当前没有可展示的剧本，请先新建一部用于主链路演示。
      </article>

      <div v-if="hasMoreScripts" class="flex justify-center pt-2">
        <button
          data-testid="load-more-scripts"
          class="larp-creator-btn-secondary rounded-full px-5 py-3 text-sm font-medium"
          type="button"
          @click="handleLoadMoreScripts"
        >
          加载更多
        </button>
      </div>
    </section>
  </div>
</template>
