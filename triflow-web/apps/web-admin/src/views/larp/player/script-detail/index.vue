<script setup lang="ts">
import type { MatchTicketCreateDTO, MatchTicketVO, PlayerScriptDetail } from '#/api/larp/player';

import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import {
  cancelMatchTicket,
  createMatchTicket,
  getMatchTicketDetail,
  getPlayerScriptDetail,
} from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const detail = ref<PlayerScriptDetail | null>(null);
const errorMessage = ref('');

// Matching state
const isMatching = ref(false);
const matchSubmitting = ref(false);
const matchTicket = ref<MatchTicketVO | null>(null);
const matchError = ref('');
const matchTimer = ref(0);
let pollTimer: ReturnType<typeof setInterval> | null = null;
let timerInterval: ReturnType<typeof setInterval> | null = null;
let acceptCountdownInterval: ReturnType<typeof setInterval> | null = null;
// 15s accept/decline countdown
const acceptCountdown = ref(0);
const matchPollIntervalMs = computed(() => detail.value?.playerCountMin === 2 ? 1000 : 1500);

const matchForm = reactive({
  experienceLevel: 'NEW_PLAYER',
  interestTags: ['汉服爱好者', '古典文学迷'],
  gamePreferences: ['推理型'],
  allowRelaxation: true,
  timeBudgetMinutes: 5,
});
const interestTagOptions = ['汉服爱好者', '古典文学迷', '国风美术党', '历史考据党'];
const gamePreferenceOptions = ['推理型', '情感型', '阵营型', '轻恐型'];

const scriptId = computed(() => String(route.params.scriptId ?? ''));
const canStartMatch = computed(() => detail.value?.entryStatus === 'OPEN');
const requiredPlayers = computed(() => matchTicket.value?.requiredPlayerCount ?? detail.value?.playerCountMin ?? 0);
const currentPlayers = computed(() => matchTicket.value?.currentPlayerCount ?? 0);
const matchPlayerCountText = computed(() => {
  if (requiredPlayers.value <= 0) {
    return '--';
  }
  return `${currentPlayers.value}/${requiredPlayers.value}`;
});
const showMatchModal = computed(() =>
  matchTicket.value?.matchStatus === 'MATCHED' && isMatching.value,
);
const matchProgressWidth = computed(() => {
  if (!matchTicket.value) {
    return '0%';
  }
  if (matchTicket.value.matchStatus === 'MATCHED') {
    return '100%';
  }
  if (matchTicket.value.matchStatus === 'CANDIDATE_READY') {
    return '80%';
  }
  if (requiredPlayers.value > 0) {
    return `${Math.max(20, Math.min(60, Math.round((currentPlayers.value / requiredPlayers.value) * 40)))}%`;
  }
  return '20%';
});

const matchStatusText = computed(() => {
  switch (matchTicket.value?.matchStatus) {
    case 'PENDING_MATCH': return '正在匹配玩家...';
    case 'CANDIDATE_READY': return '已找到对手！';
    case 'MATCHED': return '匹配成功！';
    case 'FAILED': return '匹配超时';
    case 'CANCELLED': return '已取消';
    default: return '连接中...';
  }
});

const matchStatusIcon = computed(() => {
  switch (matchTicket.value?.matchStatus) {
    case 'PENDING_MATCH': return '🔍';
    case 'CANDIDATE_READY': return '⚡';
    case 'MATCHED': return '✅';
    case 'FAILED': return '❌';
    case 'CANCELLED': return '↩';
    default: return '⏳';
  }
});

function formatTimer(seconds: number): string {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

function toggleMatchTag(target: string[], value: string) {
  const index = target.indexOf(value);
  if (index >= 0) {
    target.splice(index, 1);
    return;
  }
  target.push(value);
}

async function startMatch() {
  if (!detail.value) return;

  matchSubmitting.value = true;
  matchError.value = '';
  const payload: MatchTicketCreateDTO = {
    scriptId: detail.value.scriptId,
    experienceLevel: matchForm.experienceLevel,
    interestTags: [...matchForm.interestTags],
    gamePreferences: [...matchForm.gamePreferences],
    preferredRoleTags: [...matchForm.interestTags, ...matchForm.gamePreferences],
    teamMode: matchForm.gamePreferences[0] ?? '推理型',
    maxWaitSeconds: matchForm.timeBudgetMinutes * 60,
    allowRelaxation: matchForm.allowRelaxation,
    timeBudgetMinutes: matchForm.timeBudgetMinutes,
    clientRequestId: `web-player-${detail.value.scriptId}-${Date.now()}`,
  };

  try {
    matchTicket.value = await createMatchTicket(payload);
    isMatching.value = true;
    matchTimer.value = 0;
    larpStore.updateCurrentContext({
      scriptId: String(detail.value.scriptId),
      ticketId: String(matchTicket.value.ticketId),
    });
    // Start polling
    await pollMatchStatus();
    const matchStatus = matchTicket.value?.matchStatus;
    if (!['MATCHED', 'CANCELLED', 'FAILED'].includes(matchStatus ?? '')) {
      timerInterval = setInterval(() => { matchTimer.value++; }, 1000);
      pollTimer = setInterval(async () => { await pollMatchStatus(); }, matchPollIntervalMs.value);
    }
  } catch (error) {
    matchError.value = error instanceof Error ? error.message : '发起匹配失败';
    isMatching.value = false;
  } finally {
    matchSubmitting.value = false;
  }
}

async function pollMatchStatus() {
  if (!matchTicket.value?.ticketId) return;
  try {
    matchTicket.value = await getMatchTicketDetail(String(matchTicket.value.ticketId));

    if (matchTicket.value.matchStatus === 'MATCHED') {
      startAcceptCountdown();
      stopMatchPolling();
    }

    if (['CANCELLED', 'FAILED'].includes(matchTicket.value.matchStatus)) {
      stopPolling();
    }
  } catch {
    // Silently ignore poll errors
  }
}

function startAcceptCountdown() {
  if (acceptCountdownInterval) {
    return;
  }
  acceptCountdown.value = 15;
  acceptCountdownInterval = setInterval(() => {
    acceptCountdown.value--;
    if (acceptCountdown.value <= 0) {
      stopAcceptCountdown();
      void cancelMatch();
    }
  }, 1000);
}

function stopAcceptCountdown() {
  if (acceptCountdownInterval) {
    clearInterval(acceptCountdownInterval);
    acceptCountdownInterval = null;
  }
  acceptCountdown.value = 0;
}

function stopMatchPolling() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
  if (timerInterval) { clearInterval(timerInterval); timerInterval = null; }
}

function stopPolling() {
  stopMatchPolling();
  stopAcceptCountdown();
}

async function acceptMatch() {
  stopPolling();
  const sessionId = matchTicket.value?.candidateSessionId;
  const roomId = matchTicket.value?.candidateRoomId;
  if (!sessionId && !roomId) return;
  isMatching.value = false;
  await nextTick();
  if (sessionId) {
    router.push(`/player/sessions/${sessionId}`);
    return;
  }
  router.push(`/player/rooms/${roomId}/opening`);
}

async function declineMatch() {
  const oldTicketId = matchTicket.value?.ticketId;
  stopAcceptCountdown();
  stopPolling();

  try {
    if (oldTicketId) {
      await cancelMatchTicket(String(oldTicketId));
    }
  } catch {
    // Ignore cancel errors
  }

  isMatching.value = false;
  matchTicket.value = null;
  matchTimer.value = 0;
  matchError.value = '';
}

async function cancelMatch() {
  if (!matchTicket.value?.ticketId) {
    isMatching.value = false;
    return;
  }
  try {
    await cancelMatchTicket(String(matchTicket.value.ticketId));
  } catch {
    // Ignore cancel errors
  }
  stopPolling();
  isMatching.value = false;
  matchTicket.value = null;
  matchTimer.value = 0;
}

async function loadDetail() {
  loading.value = true;
  errorMessage.value = '';
  try {
    detail.value = await getPlayerScriptDetail(scriptId.value);
    larpStore.updateCurrentContext({ scriptId: scriptId.value });
    larpStore.setPageStatus('playerScriptDetail', 'READY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '剧本详情加载失败';
    larpStore.setPageStatus('playerScriptDetail', 'ERROR');
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  larpStore.markVisited('playerScriptDetail');
  void loadDetail();
});

onUnmounted(() => {
  stopPolling();
});
</script>

<template>
  <!-- LoL Style Match Overlay - Floating Card at Top -->
  <Transition name="match-slide">
    <div
      v-if="isMatching"
      class="fixed inset-x-0 top-0 z-50 flex items-center justify-center px-4 pt-4"
    >
      <div class="relative w-full max-w-lg rounded-2xl border border-[var(--larp-panel-border-strong)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg-deep)] p-5 shadow-2xl shadow-black/60">
        <!-- Top glow line -->
        <div class="absolute inset-x-4 -top-px h-px bg-gradient-to-r from-transparent via-[var(--larp-gold)] to-transparent"></div>

        <!-- Header -->
        <div class="flex items-center justify-between">
          <div class="flex items-center gap-3">
            <!-- Animated spinner / status icon -->
            <div class="relative flex h-10 w-10 items-center justify-center">
              <div
                v-if="matchTicket?.matchStatus === 'PENDING_MATCH'"
                class="h-8 w-8 animate-spin rounded-full border-2 border-[var(--larp-gold)] border-t-transparent"
              ></div>
              <span v-else class="text-2xl">{{ matchStatusIcon }}</span>
            </div>
            <div>
              <p class="text-sm font-medium text-[var(--larp-text-primary)]">{{ detail?.title ?? '剧本匹配' }}</p>
              <p class="mt-0.5 text-xs text-[var(--larp-text-secondary)]">{{ matchStatusText }}</p>
            </div>
          </div>
          <div class="flex items-center gap-3">
            <div
              data-testid="match-player-count"
              class="rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-panel-bg)] px-3 py-1.5 text-center"
            >
              <p class="text-[10px] uppercase tracking-wider text-[var(--larp-text-muted)]">队列</p>
              <p class="text-sm font-semibold text-[var(--larp-gold)]">{{ matchPlayerCountText }}</p>
            </div>
            <!-- Timer -->
            <div class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1.5 font-mono text-lg text-[var(--larp-gold)]">
              {{ formatTimer(matchTimer) }}
            </div>
            <!-- Cancel -->
            <button
              v-if="matchTicket?.matchStatus !== 'MATCHED'"
              class="rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-1.5 text-xs text-[var(--larp-danger-text)] transition hover:brightness-110"
              @click="cancelMatch"
            >
              取消匹配
            </button>
          </div>
        </div>

        <!-- Progress bar -->
        <div class="mt-4 h-1.5 overflow-hidden rounded-full bg-[var(--larp-panel-bg)]">
          <div
            class="h-full rounded-full bg-gradient-to-r from-[var(--larp-gold-strong)] to-[var(--larp-gold)] transition-all duration-500"
            :style="{ width: matchProgressWidth }"
          ></div>
        </div>

        <!-- Status detail -->
        <div class="mt-3 flex items-center justify-between text-xs text-[var(--larp-text-secondary)]">
          <span>{{ matchStatusText }}</span>
          <span>当前队列 {{ matchPlayerCountText }} · 目标 {{ detail?.playerCountMin }}-{{ detail?.playerCountMax }} 人局</span>
        </div>

        <!-- Matched / Candidate Ready: Show Enter Room + Cancel button -->
        <div v-if="['MATCHED', 'CANDIDATE_READY'].includes(matchTicket?.matchStatus ?? '')" class="mt-4 flex gap-2">
          <button
            data-testid="match-primary-action"
            class="flex-1 rounded-xl border border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] px-4 py-2.5 text-sm font-medium text-[var(--larp-success-text)] shadow transition hover:brightness-110"
            @click="acceptMatch"
          >
            ⚔️ 进入剧本
          </button>
          <button
            data-testid="match-decline-action"
            class="rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-2.5 text-sm text-[var(--larp-danger-text)] transition hover:brightness-110"
            @click="cancelMatch"
          >
            取消匹配
          </button>
        </div>

        <!-- Pulsing dot animation -->
        <div v-else class="mt-4 flex items-center justify-between">
          <div class="flex items-center gap-1.5">
            <div class="h-1.5 w-1.5 animate-pulse rounded-full bg-[var(--larp-gold)]"></div>
            <div class="h-1.5 w-1.5 animate-pulse rounded-full bg-[var(--larp-gold)]" style="animation-delay: 0.2s"></div>
            <div class="h-1.5 w-1.5 animate-pulse rounded-full bg-[var(--larp-gold)]" style="animation-delay: 0.4s"></div>
          </div>
          <button
            class="rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-3 py-1 text-xs text-[var(--larp-danger-text)] transition hover:brightness-110"
            @click="cancelMatch"
          >
            取消匹配
          </button>
        </div>
      </div>
    </div>
  </Transition>

  <!-- Match Success Modal -->
  <Transition name="modal-fade">
    <div
      v-if="showMatchModal"
      class="fixed inset-0 z-[60] flex items-center justify-center bg-black/70 backdrop-blur-sm"
    >
      <div class="relative w-full max-w-md rounded-3xl border border-[var(--larp-panel-border-strong)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg-deep)] p-8 text-center shadow-2xl shadow-black/80">
        <!-- Glow -->
        <div class="absolute inset-0 rounded-3xl bg-gradient-to-b from-[var(--larp-gold-soft)] to-transparent"></div>

        <!-- Top decorative line -->
        <div class="absolute inset-x-8 -top-px h-px bg-gradient-to-r from-transparent via-[var(--larp-gold)] to-transparent"></div>

        <!-- Icon -->
        <div class="mx-auto mt-2 flex h-16 w-16 items-center justify-center rounded-full bg-[var(--larp-success-bg)]">
          <span class="text-3xl">⚔️</span>
        </div>

        <h2 class="relative mt-4 text-2xl font-bold text-[var(--larp-text-primary)]">
          {{ matchTicket?.matchStatus === 'MATCHED' ? '匹配成功！' : '即将就绪...' }}
        </h2>
        <p class="relative mt-2 text-sm text-[var(--larp-text-secondary)]">
          {{ matchTicket?.matchStatus === 'MATCHED'
            ? '剧本房间已准备就绪，' + (detail?.title ?? '剧本') + ' 等待你的到来'
            : '正在锁定房间，请稍候...' }}
        </p>

        <!-- Room info -->
        <div class="relative mt-6 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4">
          <div class="grid grid-cols-3 gap-3 text-center">
            <div>
              <p class="text-xs text-[var(--larp-text-secondary)]">房间号</p>
              <p class="mt-1 font-mono text-lg text-[var(--larp-gold)]">{{ matchTicket?.candidateRoomId ?? '--' }}</p>
            </div>
            <div>
              <p class="text-xs text-[var(--larp-text-secondary)]">成局人数</p>
              <p class="mt-1 text-lg font-semibold text-[var(--larp-text-primary)]">{{ matchPlayerCountText }}</p>
            </div>
            <div>
              <p class="text-xs text-[var(--larp-text-secondary)]">你的角色</p>
              <p class="mt-1 text-lg text-[var(--larp-text-primary)]">即将分配</p>
            </div>
          </div>
        </div>

        <!-- Timer bar -->
        <div class="relative mt-4">
          <div class="h-1.5 overflow-hidden rounded-full bg-[var(--larp-panel-bg)]">
            <div
              class="h-full rounded-full bg-gradient-to-r from-[var(--larp-gold-strong)] to-[var(--larp-danger-text)] transition-all duration-1000"
              :style="{ width: acceptCountdown > 0 ? (acceptCountdown / 15 * 100) + '%' : '0%' }"
            ></div>
          </div>
          <p class="mt-2 text-xs text-[var(--larp-text-secondary)]">
            请在 <strong class="text-[var(--larp-gold)]">{{ acceptCountdown }}</strong> 秒内接受，否则将退出匹配
          </p>
        </div>

        <!-- Buttons -->
        <div class="relative mt-6 flex gap-4">
          <button
            data-testid="match-modal-primary-action"
            class="flex-1 rounded-2xl bg-gradient-to-b from-[var(--larp-gold)] to-[var(--larp-gold-strong)] px-6 py-3.5 text-base font-medium text-[#1f160a] shadow-lg shadow-black/30 transition hover:brightness-105"
            @click="acceptMatch"
          >
            接受 · 进入剧本
          </button>
          <button
            data-testid="match-modal-decline-action"
            class="flex-1 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-6 py-3.5 text-base font-medium text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-gold)]"
            @click="declineMatch"
          >
            拒绝
          </button>
        </div>
      </div>
    </div>
  </Transition>

  <!-- Main Page Content -->
  <div class="min-h-full bg-[var(--larp-page-bg-deep)] px-6 py-6 text-[var(--larp-text-primary)]">
    <!-- Back button -->
    <button
      class="mb-4 flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2 text-sm text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-text-primary)]"
      type="button"
      @click="router.push('/player/lobby')"
    >
      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7"/></svg>
      返回大厅
    </button>

    <section v-if="detail" class="grid gap-5 xl:grid-cols-[1.6fr_1fr]">
      <!-- Left: Script Info -->
      <article class="rounded-3xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-6">
        <!-- Tag line -->
        <div class="mb-3 flex items-center gap-2">
          <div class="h-px flex-1 bg-gradient-to-r from-transparent to-[var(--larp-panel-border-strong)]"></div>
          <span class="text-xs uppercase tracking-widest text-[var(--larp-text-muted)]">{{ detail.worldType }}</span>
          <div class="h-px flex-1 bg-gradient-to-l from-transparent to-[var(--larp-panel-border-strong)]"></div>
        </div>

        <h1 class="text-3xl font-bold text-[var(--larp-text-primary)]">{{ detail.title }}</h1>

        <!-- Tags -->
        <div class="mt-4 flex flex-wrap gap-2">
          <span class="rounded-lg border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-gold)]">{{ detail.theme }}</span>
          <span class="rounded-lg border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-gold)]">
            👥 {{ detail.playerCountMin }}-{{ detail.playerCountMax }} 人
          </span>
          <span class="rounded-lg border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-gold)]">
            ⏱ {{ detail.expectedDurationMinutes }} 分钟
          </span>
          <span
            class="rounded-lg border px-3 py-1 text-xs"
            :class="detail.entryStatus === 'OPEN'
              ? 'border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] text-[var(--larp-success-text)]'
              : 'border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] text-[var(--larp-danger-text)]'"
          >
            {{ detail.entryStatus === 'OPEN' ? '🟢 可进入匹配' : '🔴 暂不可匹配' }}
          </span>
        </div>

        <!-- Summary -->
        <div class="mt-6 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5">
          <h3 class="text-sm font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">剧本简介</h3>
          <p class="mt-3 leading-7 text-[var(--larp-text-primary)]">{{ detail.summary }}</p>
        </div>

        <!-- Matching notes -->
        <div class="mt-5">
          <h3 class="mb-3 text-sm font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">匹配说明</h3>
          <div class="space-y-2">
            <div
              v-for="(note, i) in detail.matchingNotes"
              :key="i"
              class="flex items-start gap-3 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3"
            >
              <span class="mt-0.5 text-sm text-[var(--larp-text-muted)]">{{ i + 1 }}</span>
              <p class="text-sm text-[var(--larp-text-primary)]">{{ note }}</p>
            </div>
          </div>
        </div>
      </article>

      <!-- Right: Match Panel -->
      <aside class="rounded-3xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-6">
        <!-- Decorative top -->
        <div class="mb-4 text-center">
          <div class="mx-auto h-px w-16 bg-gradient-to-r from-transparent via-[var(--larp-gold-strong)] to-transparent"></div>
        </div>

        <div class="text-center">
          <p class="text-xs uppercase tracking-widest text-[var(--larp-text-secondary)]">Ready to Play</p>
          <h2 class="mt-2 text-xl font-bold text-[var(--larp-text-primary)]">开始匹配</h2>
          <p class="mt-2 text-sm text-[var(--larp-text-secondary)]">
            选择你的游戏偏好，系统将为你自动匹配对手
          </p>
        </div>

        <!-- Match Options -->
        <div class="mt-6 space-y-4">
          <div>
            <label class="mb-2 block text-xs text-[var(--larp-text-secondary)]">经验等级</label>
            <div class="grid grid-cols-3 gap-2">
              <button
                v-for="level in [
                  { value: 'NEW_PLAYER', label: '萌新' },
                  { value: 'REGULAR', label: '老手' },
                  { value: 'MASTER', label: '大师' },
                ]"
                :key="level.value"
                class="rounded-xl border py-2.5 text-xs font-medium transition"
                :class="matchForm.experienceLevel === level.value
                  ? 'border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold)] text-[#1f160a]'
                  : 'border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)] hover:border-[var(--larp-panel-border-strong)]'"
                @click="matchForm.experienceLevel = level.value"
              >
                {{ level.label }}
              </button>
            </div>
          </div>

          <div>
            <label class="mb-2 block text-xs text-[var(--larp-text-secondary)]">兴趣标签</label>
            <div class="grid grid-cols-2 gap-2">
              <button
                v-for="tag in interestTagOptions"
                :key="tag"
                class="min-h-9 rounded-xl border px-2 py-2 text-xs font-medium transition"
                :class="matchForm.interestTags.includes(tag)
                  ? 'border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold)] text-[#1f160a]'
                  : 'border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)] hover:border-[var(--larp-panel-border-strong)]'"
                @click="toggleMatchTag(matchForm.interestTags, tag)"
              >
                {{ tag }}
              </button>
            </div>
          </div>

          <div>
            <label class="mb-2 block text-xs text-[var(--larp-text-secondary)]">游戏偏好</label>
            <div class="grid grid-cols-2 gap-2">
              <button
                v-for="preference in gamePreferenceOptions"
                :key="preference"
                class="min-h-9 rounded-xl border px-2 py-2 text-xs font-medium transition"
                :class="matchForm.gamePreferences.includes(preference)
                  ? 'border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold)] text-[#1f160a]'
                  : 'border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)] hover:border-[var(--larp-panel-border-strong)]'"
                @click="toggleMatchTag(matchForm.gamePreferences, preference)"
              >
                {{ preference }}
              </button>
            </div>
          </div>

          <div>
            <label class="mb-2 block text-xs text-[var(--larp-text-secondary)]">等待时长（分钟）</label>
            <div class="grid grid-cols-4 gap-2">
              <button
                v-for="min in [3, 5, 10, 15]"
                :key="min"
                class="rounded-xl border py-2 text-xs font-medium transition"
                :class="matchForm.timeBudgetMinutes === min
                  ? 'border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold)] text-[#1f160a]'
                  : 'border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)] hover:border-[var(--larp-panel-border-strong)]'"
                @click="matchForm.timeBudgetMinutes = min"
              >
                {{ min }}min
              </button>
            </div>
          </div>

          <label class="flex cursor-pointer items-center gap-3 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 transition hover:border-[var(--larp-panel-border-strong)]">
            <div
              class="h-5 w-9 rounded-full p-0.5 transition"
              :class="matchForm.allowRelaxation ? 'bg-[var(--larp-success-border)]' : 'bg-[var(--larp-panel-border)]'"
            >
              <div
                class="h-4 w-4 rounded-full bg-[var(--larp-gold)] transition"
                :class="matchForm.allowRelaxation ? 'translate-x-4' : 'translate-x-0'"
              ></div>
            </div>
            <input v-model="matchForm.allowRelaxation" type="checkbox" class="hidden" />
            <div>
              <p class="text-sm text-[var(--larp-text-primary)]">放宽匹配条件</p>
              <p class="text-xs text-[var(--larp-text-muted)]">允许与不同经验等级的玩家匹配</p>
            </div>
          </label>
        </div>

        <p v-if="matchError" class="mt-4 rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
          {{ matchError }}
        </p>

        <!-- Start Button -->
        <button
          data-testid="start-match"
          :disabled="matchSubmitting || !canStartMatch || isMatching"
          class="mt-6 w-full rounded-2xl bg-gradient-to-b from-[var(--larp-gold)] to-[var(--larp-gold-strong)] px-4 py-4 text-base font-bold text-[#1f160a] shadow-lg shadow-black/30 transition hover:brightness-105 disabled:cursor-not-allowed disabled:opacity-50"
          @click="startMatch"
        >
          <span v-if="matchSubmitting">正在发起匹配...</span>
          <span v-else-if="isMatching">匹配中...</span>
          <span v-else>⚔️ 开始匹配</span>
        </button>

        <p class="mt-3 text-center text-xs text-[var(--larp-text-muted)]">
          匹配成功后可选择接受或拒绝，拒绝后将退出匹配
        </p>
      </aside>
    </section>

    <section v-else-if="loading" class="flex h-64 items-center justify-center">
      <div class="h-10 w-10 animate-spin rounded-full border-2 border-[var(--larp-gold-strong)] border-t-transparent"></div>
    </section>

    <section
      v-else
      class="rounded-3xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] p-6 text-[var(--larp-danger-text)]"
    >
      {{ errorMessage || '未找到剧本详情。' }}
    </section>
  </div>
</template>

<style scoped>
.match-slide-enter-active,
.match-slide-leave-active {
  transition: all 0.4s cubic-bezier(0.4, 0, 0.2, 1);
}
.match-slide-enter-from,
.match-slide-leave-to {
  opacity: 0;
  transform: translateY(-20px);
}

.modal-fade-enter-active,
.modal-fade-leave-active {
  transition: all 0.3s ease;
}
.modal-fade-enter-from,
.modal-fade-leave-to {
  opacity: 0;
}
.modal-fade-enter-from > div,
.modal-fade-leave-to > div {
  transform: scale(0.95);
}

@keyframes shrink {
  from { width: 100%; }
  to { width: 0%; }
}
</style>
