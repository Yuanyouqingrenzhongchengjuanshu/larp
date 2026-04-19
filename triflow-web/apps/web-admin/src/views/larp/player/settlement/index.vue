<script setup lang="ts">
import type { SessionSettlementVO } from '#/api/larp/player';

import { computed, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getSessionSettlement } from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const errorMessage = ref('');
const settlement = ref<SessionSettlementVO | null>(null);
const feedbackScores = ref<Record<string, number>>({});
const feedbackComment = ref('');
const feedbackError = ref('');

const feedbackDimensions = computed(() => settlement.value?.playerFeedback?.dimensions ?? []);

async function loadSettlement() {
  loading.value = true;
  errorMessage.value = '';
  feedbackScores.value = {};
  feedbackComment.value = '';
  feedbackError.value = '';
  larpStore.setPageStatus('playerSettlement', 'LOADING');

  try {
    const result = await getSessionSettlement(String(route.params.sessionId ?? ''));
    settlement.value = result;
    larpStore.updateCurrentContext({
      roomId: String(result.roomId),
      sessionId: String(result.sessionId),
    });
    larpStore.setPageStatus('playerSettlement', 'FINISHED');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '结算结果加载失败';
    larpStore.setPageStatus('playerSettlement', 'ERROR');
  } finally {
    loading.value = false;
  }
}

function backToLobby() {
  larpStore.resetCurrentContext();
  router.push('/player/lobby');
}

function submitPlayerFeedback() {
  if (feedbackDimensions.value.some((item) => !feedbackScores.value[item.code])) {
    feedbackError.value = '请先完成每个反馈维度的评分';
    return;
  }
  feedbackError.value = '';
  backToLobby();
}

onMounted(() => {
  larpStore.markVisited('playerSettlement');
});

watch(() => String(route.params.sessionId ?? ''), (nextSessionId, previousSessionId) => {
  if (!nextSessionId || nextSessionId === previousSessionId) {
    return;
  }
  settlement.value = null;
  errorMessage.value = '';
  void loadSettlement();
}, { immediate: true });
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] px-6 py-6 text-[var(--larp-text-primary)]">
    <section
      v-if="settlement"
      class="mx-auto max-w-5xl rounded-[32px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm"
    >
      <div class="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div>
          <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Settlement</p>
          <h1 class="mt-2 text-3xl font-semibold">本局结算结果</h1>
          <p class="mt-3 max-w-3xl text-sm leading-6 text-[var(--larp-text-secondary)]">
            当前结算页会展示样例剧本的结局、阵营结果、角色结果和单局反馈出口。
          </p>
        </div>
        <div class="rounded-2xl bg-[var(--larp-gold-soft)] px-4 py-3 text-sm text-[var(--larp-text-secondary)]">
          会话 {{ settlement.sessionId }} · 房间 {{ settlement.roomId }}
        </div>
      </div>

      <div class="mt-6 grid gap-4 md:grid-cols-3">
        <div class="rounded-[24px] bg-[var(--larp-panel-bg-strong)] p-5">
          <p class="text-xs uppercase tracking-[0.28em] text-[var(--larp-text-muted)]">Ending Type</p>
          <p class="mt-3 text-xl font-semibold">{{ settlement.endingType }}</p>
        </div>
        <div class="rounded-[24px] bg-[var(--larp-panel-bg-strong)] p-5">
          <p class="text-xs uppercase tracking-[0.28em] text-[var(--larp-text-muted)]">Settled At</p>
          <p class="mt-3 text-sm font-semibold">{{ settlement.settledAt }}</p>
        </div>
        <div class="rounded-[24px] bg-[var(--larp-panel-bg-strong)] p-5">
          <p class="text-xs uppercase tracking-[0.28em] text-[var(--larp-text-muted)]">Page Status</p>
          <p class="mt-3 text-xl font-semibold">{{ larpStore.pageStatusMap.playerSettlement }}</p>
        </div>
      </div>

      <section class="mt-6 rounded-[28px] border border-[var(--larp-panel-border)] bg-[linear-gradient(180deg,var(--larp-panel-bg)_0%,var(--larp-panel-bg-strong)_100%)] p-6">
        <h2 class="text-xl font-semibold">局后总结</h2>
        <p class="mt-4 text-sm leading-7 text-[var(--larp-text-primary)]">
          {{ settlement.resultSummary }}
        </p>
      </section>

      <section
        v-if="settlement.campResult?.length"
        class="mt-6 rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6"
      >
        <h2 class="text-xl font-semibold">阵营结果</h2>
        <div class="mt-4 grid gap-4 md:grid-cols-2">
          <article
            v-for="item in settlement.campResult"
            :key="item.campName"
            class="rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] p-5"
          >
            <div class="flex items-center justify-between gap-3">
              <h3 class="text-base font-semibold">{{ item.campName }}</h3>
              <span class="rounded-full bg-[var(--larp-gold-soft)] px-3 py-1 text-xs text-[var(--larp-gold)]">
                {{ item.result }}
              </span>
            </div>
            <p class="mt-3 text-sm leading-6 text-[var(--larp-text-secondary)]">{{ item.summary }}</p>
          </article>
        </div>
      </section>

      <section
        v-if="settlement.roleOutcome?.length"
        class="mt-6 rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6"
      >
        <h2 class="text-xl font-semibold">角色结果</h2>
        <div class="mt-4 grid gap-4 md:grid-cols-2">
          <article
            v-for="item in settlement.roleOutcome"
            :key="item.roleId"
            class="rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] p-5"
          >
            <div class="flex items-center justify-between gap-3">
              <div>
                <h3 class="text-base font-semibold">{{ item.roleName }}</h3>
                <p class="mt-1 text-xs text-[var(--larp-text-muted)]">{{ item.camp }}</p>
              </div>
              <span class="rounded-full bg-[var(--larp-page-bg)] px-3 py-1 text-xs text-[var(--larp-text-secondary)]">
                {{ item.result }}
              </span>
            </div>
            <p class="mt-3 text-sm leading-6 text-[var(--larp-text-secondary)]">{{ item.summary }}</p>
          </article>
        </div>
      </section>

      <section
        v-if="settlement.playerFeedback?.dimensions?.length"
        class="mt-6 rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6"
      >
        <div class="flex flex-col gap-2">
          <h2 class="text-xl font-semibold">{{ settlement.playerFeedback.title }}</h2>
          <p class="text-sm leading-6 text-[var(--larp-text-secondary)]">
            {{ settlement.playerFeedback.description }}
          </p>
        </div>

        <div class="mt-5 space-y-4">
          <article
            v-for="dimension in settlement.playerFeedback.dimensions"
            :key="dimension.code"
            class="rounded-[24px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] p-5"
          >
            <div class="flex flex-col gap-2 md:flex-row md:items-start md:justify-between">
              <div>
                <h3 class="text-base font-semibold">{{ dimension.label }}</h3>
                <p class="mt-1 text-sm leading-6 text-[var(--larp-text-secondary)]">{{ dimension.hint }}</p>
              </div>
              <div class="flex flex-wrap gap-2">
                <button
                  v-for="score in [1, 2, 3, 4, 5]"
                  :key="score"
                  :data-testid="`feedback-score-${dimension.code}-${score}`"
                  class="rounded-xl px-3 py-2 text-sm transition"
                  :class="feedbackScores[dimension.code] === score
                    ? 'bg-[var(--larp-gold-strong)] text-white'
                    : 'border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)]'"
                  type="button"
                  @click="feedbackScores[dimension.code] = score"
                >
                  {{ score }}
                </button>
              </div>
            </div>
          </article>
        </div>

        <div class="mt-5">
          <label class="text-sm font-medium text-[var(--larp-text-primary)]" for="player-feedback-comment">补充意见</label>
          <textarea
            id="player-feedback-comment"
            data-testid="player-feedback-comment"
            v-model="feedbackComment"
            class="mt-2 min-h-[120px] w-full rounded-[20px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-3 text-sm text-[var(--larp-text-primary)] outline-none focus:border-[var(--larp-panel-border-strong)]"
            placeholder="记录你对节奏、线索和 NPC 表现的真实感受。"
          />
        </div>

        <p
          v-if="feedbackError"
          class="mt-4 rounded-2xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]"
        >
          {{ feedbackError }}
        </p>

        <div class="mt-5 flex flex-wrap gap-3">
          <button
            data-testid="submit-player-feedback"
            class="rounded-2xl bg-[var(--larp-gold-strong)] px-5 py-3 text-sm font-medium text-white transition hover:brightness-110"
            type="button"
            @click="submitPlayerFeedback"
          >
            提交反馈并返回大厅
          </button>
        </div>
      </section>

      <div class="mt-6 flex flex-wrap gap-3">
        <button
          data-testid="back-to-lobby"
          class="rounded-2xl bg-[var(--larp-gold-strong)] px-5 py-3 text-sm font-medium text-white transition hover:brightness-110"
          type="button"
          @click="backToLobby"
        >
          返回大厅
        </button>
        <button
          class="rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-5 py-3 text-sm font-medium text-[var(--larp-text-secondary)]"
          type="button"
          @click="router.push(`/player/sessions/${settlement.sessionId}`)"
        >
          回看房间
        </button>
      </div>
    </section>

    <section
      v-else-if="loading"
      class="rounded-[28px] border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 shadow-sm"
    >
      正在加载结算结果...
    </section>

    <section
      v-else
      class="rounded-[28px] border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] p-6 shadow-sm text-[var(--larp-danger-text)]"
    >
      {{ errorMessage || '结算结果不存在。' }}
    </section>
  </div>
</template>
