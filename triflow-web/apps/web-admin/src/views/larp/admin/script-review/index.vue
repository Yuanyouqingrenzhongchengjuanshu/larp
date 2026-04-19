<script setup lang="ts">
import type { AdminReviewQueueItem, ReviewDecisionDTO } from '#/api/larp/admin';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getAdminReviewQueue, submitReviewDecision } from '#/api/larp/admin';
import { useLarpStore } from '#/store/larp';

interface QueueResponseFallback {
  items?: AdminReviewQueueItem[];
  records?: AdminReviewQueueItem[];
}

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const scriptId = computed(() => String(route.params.scriptId ?? ''));
const loading = ref(false);
const submitting = ref(false);
const errorMessage = ref('');
const reviewItem = ref<AdminReviewQueueItem | null>(null);

const form = reactive<ReviewDecisionDTO>({
  versionId: '',
  decision: 'APPROVE',
  reason: '',
});

async function loadReviewItem() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('adminScriptReview', 'LOADING');

  try {
    const result = await getAdminReviewQueue({
      reviewStatus: 'PENDING_REVIEW',
      pageNo: 1,
      pageSize: 50,
    });
    const fallback = result as QueueResponseFallback;
    const items = Array.isArray(fallback.items)
      ? fallback.items
      : Array.isArray(fallback.records)
        ? fallback.records
        : [];
    reviewItem.value = items.find((item) => String(item.scriptId) === scriptId.value) ?? null;
    if (!reviewItem.value) {
      throw new Error('未找到待审核版本，请返回审核队列重试。');
    }
    form.versionId = String(reviewItem.value.versionId);
    larpStore.setPageStatus('adminScriptReview', 'READY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '审核详情加载失败';
    larpStore.setPageStatus('adminScriptReview', 'ERROR');
  } finally {
    loading.value = false;
  }
}

async function handleSubmit() {
  if (!reviewItem.value) {
    return;
  }

  submitting.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('adminScriptReview', 'SUBMITTING');

  try {
    await submitReviewDecision(String(reviewItem.value.scriptId), {
      versionId: String(reviewItem.value.versionId),
      decision: form.decision,
      reason: form.reason?.trim() || undefined,
    });
    larpStore.setPageStatus('adminScriptReview', 'REVIEW_DONE');
    router.push('/admin/review-queue');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '提交审核结论失败';
    larpStore.setPageStatus('adminScriptReview', 'ERROR');
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  larpStore.markVisited('adminScriptReview');
  larpStore.updateCurrentContext({ scriptId: scriptId.value });
  void loadReviewItem();
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] px-6 py-6 text-[var(--larp-text-primary)]">
    <button
      class="mb-4 rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-2 text-sm text-[var(--larp-text-secondary)]"
      type="button"
      @click="router.push('/admin/review-queue')"
    >
      返回审核队列
    </button>

    <section
      v-if="reviewItem"
      class="grid gap-5 xl:grid-cols-[1.45fr_1fr]"
    >
      <article class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm">
        <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Admin Review Detail</p>
        <h1 class="mt-2 text-3xl font-semibold">{{ reviewItem.title }}</h1>
        <div class="mt-4 flex flex-wrap gap-2 text-xs">
          <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">剧本 {{ reviewItem.scriptId }}</span>
          <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">版本 {{ reviewItem.versionId }}</span>
          <span class="rounded-full bg-[var(--larp-gold-strong)] px-3 py-1 text-white">{{ reviewItem.reviewStatus }}</span>
        </div>

        <dl class="mt-6 grid gap-4 rounded-[24px] bg-[var(--larp-panel-bg-strong)] p-5 text-sm md:grid-cols-2">
          <div>
            <dt class="text-[var(--larp-text-muted)]">创作者</dt>
            <dd class="mt-2 font-medium text-[var(--larp-text-primary)]">{{ reviewItem.creatorId }}</dd>
          </div>
          <div>
            <dt class="text-[var(--larp-text-muted)]">提交时间</dt>
            <dd class="mt-2 font-medium text-[var(--larp-text-primary)]">{{ reviewItem.submittedAt || '待确认' }}</dd>
          </div>
        </dl>

        <div class="mt-6 rounded-[24px] border border-dashed border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] p-5 text-sm leading-6 text-[var(--larp-text-secondary)]">
          当前 `MVP` 审核页先承接低风险审核动作：通过、驳回、退回修改。更细的版本 diff、敏感片段比对与一键回放仍待确认。
        </div>
      </article>

      <aside class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[linear-gradient(180deg,var(--larp-panel-bg)_0%,var(--larp-panel-bg-strong)_100%)] p-6 shadow-sm">
        <p class="text-sm uppercase tracking-[0.28em] text-[var(--larp-text-muted)]">Decision</p>
        <h2 class="mt-2 text-2xl font-semibold">提交审核结论</h2>

        <div class="mt-5 space-y-4">
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">审核结论</span>
            <select
              data-testid="review-decision"
              v-model="form.decision"
              class="rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 outline-none"
            >
              <option value="APPROVE">APPROVE</option>
              <option value="REJECT">REJECT</option>
              <option value="RETURN_FOR_UPDATE">RETURN_FOR_UPDATE</option>
            </select>
          </label>

          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">审核说明</span>
            <textarea
              data-testid="review-reason"
              v-model="form.reason"
              class="min-h-36 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 outline-none"
              placeholder="说明审核依据、需修改点或放行理由"
            />
          </label>
        </div>

        <p v-if="errorMessage" class="mt-4 rounded-2xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
          {{ errorMessage }}
        </p>

        <button
          data-testid="submit-review"
          :disabled="submitting"
          class="mt-5 w-full rounded-2xl bg-[var(--larp-success-text)] px-4 py-3 text-sm font-medium text-white"
          type="button"
          @click="handleSubmit"
        >
          {{ submitting ? '提交中...' : '提交审核结果' }}
        </button>
      </aside>
    </section>

    <section
      v-else-if="loading"
      class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm"
    >
      正在加载审核详情...
    </section>

    <section
      v-else
      class="rounded-[28px] border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] p-6 shadow-sm text-[var(--larp-danger-text)]"
    >
      {{ errorMessage || '未找到可审核的剧本版本。' }}
    </section>
  </div>
</template>
