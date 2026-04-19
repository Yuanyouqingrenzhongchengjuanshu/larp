<script setup lang="ts">
import type { AdminSessionDetailVO } from '#/api/larp/admin';

import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getAdminSessionDetail } from '#/api/larp/admin';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const sessionId = computed(() => String(route.params.sessionId ?? ''));
const loading = ref(false);
const errorMessage = ref('');
const detail = ref<AdminSessionDetailVO | null>(null);

async function loadDetail() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('adminSessionDetail', 'LOADING');

  try {
    detail.value = await getAdminSessionDetail(sessionId.value);
    larpStore.setPageStatus('adminSessionDetail', 'READY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '会话详情加载失败';
    larpStore.setPageStatus('adminSessionDetail', 'ERROR');
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  larpStore.markVisited('adminSessionDetail');
  larpStore.updateCurrentContext({ sessionId: sessionId.value });
  void loadDetail();
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] px-6 py-6 text-[var(--larp-text-primary)]">
    <button
      class="mb-4 rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-2 text-sm text-[var(--larp-text-secondary)]"
      type="button"
      @click="router.push('/admin/risk-events')"
    >
      返回风险事件
    </button>

    <section
      v-if="detail"
      class="grid gap-5 xl:grid-cols-[1.3fr_1fr]"
    >
      <article class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm">
        <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Session Detail</p>
        <h1 class="mt-2 text-3xl font-semibold">会话 {{ detail.sessionId }}</h1>
        <div class="mt-4 flex flex-wrap gap-2 text-xs">
          <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">房间 {{ detail.roomId }}</span>
          <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">剧本 {{ detail.scriptId }}</span>
          <span class="rounded-full bg-[var(--larp-gold-strong)] px-3 py-1 text-white">{{ detail.sessionStatus }}</span>
        </div>

        <dl class="mt-6 grid gap-4 rounded-[24px] bg-[var(--larp-panel-bg-strong)] p-5 text-sm">
          <div>
            <dt class="text-[var(--larp-text-muted)]">当前阶段</dt>
            <dd class="mt-2 font-medium text-[var(--larp-text-primary)]">{{ detail.currentStageId }}</dd>
          </div>
          <div>
            <dt class="text-[var(--larp-text-muted)]">风险摘要</dt>
            <dd class="mt-2 font-medium text-[var(--larp-text-primary)]">{{ detail.riskSummary }}</dd>
          </div>
        </dl>
      </article>

      <aside class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm">
        <h2 class="text-2xl font-semibold">最近事件</h2>
        <div v-if="detail.recentEvents.length" class="mt-5 space-y-3">
          <article
            v-for="event in detail.recentEvents"
            :key="event.eventId"
            class="rounded-2xl bg-[var(--larp-panel-bg-strong)] px-4 py-4"
          >
            <p class="text-sm font-medium text-[var(--larp-text-primary)]">{{ event.summary }}</p>
            <p class="mt-2 text-xs text-[var(--larp-text-muted)]">{{ event.occurredAt }}</p>
          </article>
        </div>
        <p v-else class="mt-5 text-sm text-[var(--larp-text-muted)]">
          当前没有可展示的最近事件。
        </p>
      </aside>
    </section>

    <section
      v-else-if="loading"
      class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm"
    >
      正在加载会话详情...
    </section>

    <section
      v-else
      class="rounded-[28px] border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] p-6 shadow-sm text-[var(--larp-danger-text)]"
    >
      {{ errorMessage || '未找到会话详情。' }}
    </section>
  </div>
</template>
