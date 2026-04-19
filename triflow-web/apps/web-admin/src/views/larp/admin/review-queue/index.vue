<script setup lang="ts">
import type { AdminReviewQueueItem, AdminReviewQueueQuery } from '#/api/larp/admin';

import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { getAdminReviewQueue } from '#/api/larp/admin';
import { useLarpStore } from '#/store/larp';

interface QueueResponseFallback {
  items?: AdminReviewQueueItem[];
  records?: AdminReviewQueueItem[];
  total?: number;
  totalRow?: number;
}

const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const errorMessage = ref('');
const queueItems = ref<AdminReviewQueueItem[]>([]);
const total = ref(0);

const filters = reactive<AdminReviewQueueQuery>({
  keyword: '',
  reviewStatus: 'PENDING_REVIEW',
  pageNo: 1,
  pageSize: 10,
});

async function loadQueue() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('adminReviewQueue', 'LOADING');

  try {
    const result = await getAdminReviewQueue(filters);
    const fallback = result as QueueResponseFallback;
    const items = Array.isArray(fallback.items)
      ? fallback.items
      : Array.isArray(fallback.records)
        ? fallback.records
        : [];
    queueItems.value = items;
    total.value = Number(fallback.total ?? fallback.totalRow ?? items.length);
    larpStore.setPageStatus('adminReviewQueue', items.length > 0 ? 'READY' : 'EMPTY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '审核队列加载失败';
    larpStore.setPageStatus('adminReviewQueue', 'ERROR');
  } finally {
    loading.value = false;
  }
}

function openReview(scriptId: string) {
  larpStore.updateCurrentContext({ scriptId });
  router.push(`/admin/scripts/${scriptId}/review`);
}

onMounted(() => {
  larpStore.markVisited('adminReviewQueue');
  void loadQueue();
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] px-6 py-6 text-[var(--larp-text-primary)]">
    <section class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm">
      <div class="space-y-2">
        <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Admin Review Queue</p>
        <h1 class="text-3xl font-semibold">审核队列</h1>
        <p class="max-w-3xl text-sm leading-6 text-[var(--larp-text-secondary)]">
          当前优先承接创作端“提交发布申请”后的审核闭环。先保证队列读取、详情跳转和低风险审核动作，不扩展批量治理。
        </p>
      </div>
    </section>

    <section class="mt-5 grid gap-4 rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5 md:grid-cols-[2fr_1fr_auto]">
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[var(--larp-text-secondary)]">关键字</span>
        <input
          v-model="filters.keyword"
          class="rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-3 outline-none"
          placeholder="输入剧本标题关键字"
          type="text"
        />
      </label>
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[var(--larp-text-secondary)]">审核状态</span>
        <select
          v-model="filters.reviewStatus"
          class="rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-3 outline-none"
        >
          <option value="PENDING_REVIEW">PENDING_REVIEW</option>
          <option value="RELEASED">RELEASED</option>
          <option value="REJECTED">REJECTED</option>
          <option value="RETURN_FOR_UPDATE">RETURN_FOR_UPDATE</option>
        </select>
      </label>
      <div class="flex items-end">
        <button
          class="w-full rounded-2xl bg-[var(--larp-gold-strong)] px-4 py-3 text-sm font-medium text-white"
          type="button"
          @click="loadQueue"
        >
          {{ loading ? '加载中...' : '刷新队列' }}
        </button>
      </div>
    </section>

    <section class="mt-5 flex items-center justify-between text-sm text-[var(--larp-text-secondary)]">
      <span>当前共 {{ total }} 条审核记录</span>
      <span>页面状态：{{ larpStore.pageStatusMap.adminReviewQueue }}</span>
    </section>

    <section v-if="errorMessage" class="mt-4 rounded-2xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
      {{ errorMessage }}
    </section>

    <section class="mt-4 grid gap-4">
      <article
        v-for="item in queueItems"
        :key="`${item.scriptId}-${item.versionId}`"
        class="rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5 shadow-sm"
      >
        <div class="flex flex-wrap items-start justify-between gap-4">
          <div class="space-y-2">
            <div class="flex flex-wrap gap-2 text-xs">
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">剧本 {{ item.scriptId }}</span>
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">版本 {{ item.versionId }}</span>
              <span class="rounded-full bg-[var(--larp-gold-strong)] px-3 py-1 text-white">{{ item.reviewStatus }}</span>
            </div>
            <h2 class="text-2xl font-semibold text-[var(--larp-text-primary)]">{{ item.title }}</h2>
            <p class="text-sm text-[var(--larp-text-secondary)]">
              创作者：{{ item.creatorId }} / 提交时间：{{ item.submittedAt || '待确认' }}
            </p>
          </div>

          <button
            :data-testid="`open-review-${item.scriptId}`"
            class="rounded-2xl bg-[var(--larp-success-text)] px-5 py-3 text-sm font-medium text-white"
            type="button"
            @click="openReview(item.scriptId)"
          >
            进入审核详情
          </button>
        </div>
      </article>

      <article
        v-if="!queueItems.length && !loading && !errorMessage"
        class="rounded-[24px] border border-dashed border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 text-sm text-[var(--larp-text-muted)]"
      >
        当前没有符合条件的审核记录。
      </article>
    </section>
  </div>
</template>
