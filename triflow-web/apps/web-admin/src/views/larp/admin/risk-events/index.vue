<script setup lang="ts">
import type { AdminRiskEventQuery, AdminRiskEventVO } from '#/api/larp/admin';

import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { getAdminRiskEvents } from '#/api/larp/admin';
import { useLarpStore } from '#/store/larp';

interface RiskResponseFallback {
  items?: AdminRiskEventVO[];
  records?: AdminRiskEventVO[];
  total?: number;
  totalRow?: number;
}

const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const errorMessage = ref('');
const riskEvents = ref<AdminRiskEventVO[]>([]);
const total = ref(0);

const filters = reactive<AdminRiskEventQuery>({
  riskType: '',
  pageNo: 1,
  pageSize: 10,
});

async function loadRiskEvents() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('adminRiskEvents', 'LOADING');

  try {
    const result = await getAdminRiskEvents(filters);
    const fallback = result as RiskResponseFallback;
    const items = Array.isArray(fallback.items)
      ? fallback.items
      : Array.isArray(fallback.records)
        ? fallback.records
        : [];
    riskEvents.value = items;
    total.value = Number(fallback.total ?? fallback.totalRow ?? items.length);
    larpStore.setPageStatus('adminRiskEvents', items.length > 0 ? 'READY' : 'EMPTY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '风险事件加载失败';
    larpStore.setPageStatus('adminRiskEvents', 'ERROR');
  } finally {
    loading.value = false;
  }
}

function openSession(sessionId: string) {
  larpStore.updateCurrentContext({ sessionId });
  router.push(`/admin/sessions/${sessionId}`);
}

onMounted(() => {
  larpStore.markVisited('adminRiskEvents');
  void loadRiskEvents();
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] px-6 py-6 text-[var(--larp-text-primary)]">
    <section class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm">
      <div class="space-y-2">
        <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Risk Events</p>
        <h1 class="text-3xl font-semibold">风险事件</h1>
        <p class="max-w-3xl text-sm leading-6 text-[var(--larp-text-secondary)]">
          当前优先暴露 AI 风险与会话异常的最小查询入口，用于承接治理端“查看风险 -> 进入会话”的主链路。
        </p>
      </div>
    </section>

    <section class="mt-5 grid gap-4 rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5 md:grid-cols-[1fr_auto]">
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[var(--larp-text-secondary)]">风险类型</span>
        <input
          v-model="filters.riskType"
          class="rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-3 outline-none"
          placeholder="输入风险类型关键字"
          type="text"
        />
      </label>
      <div class="flex items-end">
        <button
          class="w-full rounded-2xl bg-[var(--larp-gold-strong)] px-4 py-3 text-sm font-medium text-white"
          type="button"
          @click="loadRiskEvents"
        >
          {{ loading ? '加载中...' : '刷新风险事件' }}
        </button>
      </div>
    </section>

    <section class="mt-5 flex items-center justify-between text-sm text-[var(--larp-text-secondary)]">
      <span>当前共 {{ total }} 条风险记录</span>
      <span>页面状态：{{ larpStore.pageStatusMap.adminRiskEvents }}</span>
    </section>

    <section v-if="errorMessage" class="mt-4 rounded-2xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
      {{ errorMessage }}
    </section>

    <section class="mt-4 grid gap-4">
      <article
        v-for="item in riskEvents"
        :key="item.riskEventId"
        class="rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5 shadow-sm"
      >
        <div class="flex flex-wrap items-start justify-between gap-4">
          <div class="space-y-2">
            <div class="flex flex-wrap gap-2 text-xs">
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-gold-strong)]">{{ item.riskType }}</span>
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">会话 {{ item.sessionId }}</span>
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-[var(--larp-text-secondary)]">剧本 {{ item.scriptId }}</span>
              <span class="rounded-full bg-[var(--larp-gold-strong)] px-3 py-1 text-white">{{ item.sessionStatus }}</span>
            </div>
            <p class="text-lg font-semibold">{{ item.summary }}</p>
            <p class="text-sm text-[var(--larp-text-secondary)]">发生时间：{{ item.occurredAt || '待确认' }}</p>
          </div>

          <button
            :data-testid="`open-session-${item.sessionId}`"
            class="rounded-2xl bg-[var(--larp-success-text)] px-5 py-3 text-sm font-medium text-white"
            type="button"
            @click="openSession(item.sessionId)"
          >
            查看会话详情
          </button>
        </div>
      </article>

      <article
        v-if="!riskEvents.length && !loading && !errorMessage"
        class="rounded-[24px] border border-dashed border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 text-sm text-[var(--larp-text-muted)]"
      >
        当前没有符合条件的风险事件。
      </article>
    </section>
  </div>
</template>
