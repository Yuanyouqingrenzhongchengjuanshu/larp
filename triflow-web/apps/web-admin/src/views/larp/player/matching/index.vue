<script setup lang="ts">
import type { MatchTicketVO } from '#/api/larp/player';

import { computed, onMounted, onUnmounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { cancelMatchTicket, getMatchTicketDetail } from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const actionLoading = ref(false);
const errorMessage = ref('');
const ticket = ref<MatchTicketVO | null>(null);
const matchTimer = ref(0);
let pollTimer: ReturnType<typeof setInterval> | null = null;
let timerInterval: ReturnType<typeof setInterval> | null = null;

const ticketId = computed(() => String(route.params.ticketId ?? ''));
const isTerminalStatus = computed(() =>
  ['MATCHED', 'FAILED', 'CANCELLED'].includes(ticket.value?.matchStatus ?? ''),
);
const playerCountText = computed(() => {
  const required = ticket.value?.requiredPlayerCount ?? 0;
  if (required <= 0) {
    return '--';
  }
  return `${ticket.value?.currentPlayerCount ?? 0}/${required}`;
});

const statusText = computed(() => {
  switch (ticket.value?.matchStatus) {
    case 'PENDING_MATCH': return '正在匹配中...';
    case 'CANDIDATE_READY': return '已找到对手！准备开战';
    case 'MATCHED': return '匹配成功！准备进入';
    case 'FAILED': return '匹配超时，请重试';
    case 'CANCELLED': return '已取消匹配';
    default: return '加载中...';
  }
});

const statusTagText = computed(() => {
  switch (ticket.value?.matchStatus) {
    case 'PENDING_MATCH': return '匹配中';
    case 'CANDIDATE_READY': return '候选已就绪';
    case 'MATCHED': return '匹配成功';
    case 'FAILED': return '匹配失败';
    case 'CANCELLED': return '已取消';
    default: return '加载中';
  }
});

const statusTagClass = computed(() => {
  switch (ticket.value?.matchStatus) {
    case 'PENDING_MATCH':
      return 'border-[var(--larp-gold)]/35 bg-[var(--larp-gold-soft)] text-[var(--larp-gold-strong)]';
    case 'CANDIDATE_READY':
      return 'border-[var(--larp-gold)]/45 bg-[var(--larp-gold-soft)] text-[var(--larp-gold)]';
    case 'MATCHED':
      return 'border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] text-[var(--larp-success-text)]';
    case 'FAILED':
    case 'CANCELLED':
      return 'border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] text-[var(--larp-danger-text)]';
    default:
      return 'border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)]';
  }
});

const statusIconClass = computed(() => {
  switch (ticket.value?.matchStatus) {
    case 'MATCHED':
      return 'bg-[var(--larp-success-bg)] text-[var(--larp-success-text)] ring-1 ring-[var(--larp-success-border)]';
    case 'FAILED':
      return 'bg-[var(--larp-danger-bg)] text-[var(--larp-danger-text)] ring-1 ring-[var(--larp-danger-border)]';
    default:
      return 'bg-[var(--larp-gold-soft)] text-[var(--larp-gold)] ring-1 ring-[var(--larp-panel-border-strong)]';
  }
});

function formatTimer(seconds: number): string {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

async function loadTicket() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const result = await getMatchTicketDetail(ticketId.value);
    ticket.value = result;
    larpStore.updateCurrentContext({
      ticketId: ticketId.value,
      roomId: result.candidateRoomId ? String(result.candidateRoomId) : '',
      sessionId: result.candidateSessionId ? String(result.candidateSessionId) : '',
    });
    larpStore.setPageStatus('playerMatching', result.matchStatus as never);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '匹配状态获取失败';
    larpStore.setPageStatus('playerMatching', 'ERROR');
  } finally {
    loading.value = false;
  }
}

async function startPolling() {
  matchTimer.value = 0;
  timerInterval = setInterval(() => { matchTimer.value++; }, 1000);
  pollTimer = setInterval(loadTicket, 3000);
}

function stopPolling() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
  if (timerInterval) { clearInterval(timerInterval); timerInterval = null; }
}

async function handleCancel() {
  actionLoading.value = true;
  errorMessage.value = '';
  try {
    ticket.value = await cancelMatchTicket(ticketId.value);
    larpStore.setPageStatus('playerMatching', ticket.value.matchStatus as never);
    stopPolling();
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '取消匹配失败';
  } finally {
    actionLoading.value = false;
  }
}

function goToRoom() {
  if (ticket.value?.candidateSessionId) {
    router.push(`/player/sessions/${ticket.value.candidateSessionId}`);
    return;
  }
  if (!ticket.value?.candidateRoomId) return;
  router.push(`/player/rooms/${ticket.value.candidateRoomId}/opening`);
}

function goBackToLobby() {
  stopPolling();
  router.push('/player/lobby');
}

onMounted(() => {
  larpStore.markVisited('playerMatching');
  larpStore.updateCurrentContext({ ticketId: ticketId.value });
  void loadTicket().then(() => {
    if (!isTerminalStatus.value) {
      startPolling();
    }
  });
});

onUnmounted(() => {
  stopPolling();
});
</script>

<template>
  <div class="flex h-screen flex-col items-center justify-center bg-[radial-gradient(circle_at_top,rgba(201,169,110,0.18),transparent_28%),linear-gradient(180deg,var(--larp-page-bg)_0%,var(--larp-page-bg-deep)_100%)] px-4 text-[var(--larp-text-primary)]">
    <!-- Match Card -->
    <div class="relative w-full max-w-lg">
      <!-- Top decorative line -->
      <div class="absolute inset-x-0 -top-8 flex justify-center">
        <div class="h-px w-32 bg-gradient-to-r from-transparent via-[var(--larp-gold)] to-transparent"></div>
      </div>

      <div class="rounded-3xl border border-[var(--larp-panel-border-strong)] bg-[linear-gradient(180deg,var(--larp-panel-bg)_0%,var(--larp-panel-bg-strong)_100%)] p-8 shadow-[0_30px_70px_-40px_rgba(0,0,0,0.58)] backdrop-blur-sm">
        <!-- Top glow -->
        <div class="absolute inset-x-0 -top-px h-px bg-gradient-to-r from-transparent via-[var(--larp-gold)] to-transparent"></div>

        <!-- Ticket info -->
        <div class="flex items-center justify-between">
          <div>
            <p class="text-xs text-[var(--larp-text-muted)]">票据编号</p>
            <p class="font-mono text-sm text-[var(--larp-text-secondary)]">#{{ ticketId }}</p>
          </div>
          <div
            class="rounded-xl border px-3 py-1 text-xs font-medium"
            :class="statusTagClass"
          >
            {{ statusTagText }}
          </div>
        </div>

        <!-- Status -->
        <div class="mt-6 text-center">
          <!-- Animated dots for waiting -->
          <div v-if="ticket?.matchStatus === 'PENDING_MATCH'" class="mb-4 flex justify-center gap-2">
            <div class="h-3 w-3 animate-bounce rounded-full bg-[var(--larp-gold)] shadow-[0_0_18px_rgba(201,169,110,0.45)]" style="animation-delay: 0ms"></div>
            <div class="h-3 w-3 animate-bounce rounded-full bg-[var(--larp-gold)] shadow-[0_0_18px_rgba(201,169,110,0.45)]" style="animation-delay: 150ms"></div>
            <div class="h-3 w-3 animate-bounce rounded-full bg-[var(--larp-gold)] shadow-[0_0_18px_rgba(201,169,110,0.45)]" style="animation-delay: 300ms"></div>
          </div>

          <!-- Success icon -->
          <div v-else-if="ticket?.matchStatus === 'MATCHED'" class="mb-4 flex justify-center">
            <div class="flex h-16 w-16 items-center justify-center rounded-full" :class="statusIconClass">
              <span class="text-3xl">⚔️</span>
            </div>
          </div>

          <!-- Failed icon -->
          <div v-else-if="ticket?.matchStatus === 'FAILED'" class="mb-4 flex justify-center">
            <div class="flex h-16 w-16 items-center justify-center rounded-full" :class="statusIconClass">
              <span class="text-3xl">⏰</span>
            </div>
          </div>

          <p class="text-lg font-medium text-[var(--larp-text-primary)]">{{ statusText }}</p>
          <p v-if="ticket?.requiredPlayerCount" class="mt-2 text-sm text-[var(--larp-text-secondary)]">
            当前队列 <span class="font-semibold text-[var(--larp-gold)]">{{ playerCountText }}</span>
          </p>
        </div>

        <!-- Timer -->
        <div v-if="!isTerminalStatus" class="mt-6">
          <div class="flex items-center justify-between text-xs text-[var(--larp-text-muted)]">
            <span>已等待</span>
            <span class="font-mono text-[var(--larp-gold)]">{{ formatTimer(matchTimer) }}</span>
          </div>
          <div class="mt-2 h-1.5 overflow-hidden rounded-full bg-[var(--larp-gold-soft)]">
            <div
              class="h-full animate-pulse rounded-full bg-gradient-to-r from-[var(--larp-gold-strong)] to-[var(--larp-gold)]"
              :style="{ width: Math.min(100, matchTimer / 60 * 100) + '%' }"
            ></div>
          </div>
        </div>

        <!-- Candidate prompt -->
        <div v-if="ticket?.matchStatus === 'CANDIDATE_READY'" class="mt-6 rounded-2xl border border-[var(--larp-gold)]/35 bg-[var(--larp-gold-soft)] p-4 text-center">
          <p class="text-xs text-[var(--larp-text-secondary)]">对局已成型</p>
          <p class="mt-1 text-sm text-[var(--larp-gold-strong)]">对手已就绪，系统正在确认房间信息</p>
        </div>

        <!-- Room info when matched -->
        <div v-if="ticket?.matchStatus === 'MATCHED' && ticket.candidateRoomId" class="mt-6 rounded-2xl border border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] p-4 text-center">
          <p class="text-xs text-[var(--larp-text-secondary)]">房间号</p>
          <p class="mt-1 font-mono text-2xl font-bold text-[var(--larp-success-text)]">{{ ticket.candidateRoomId }}</p>
        </div>

        <!-- Error -->
        <div v-if="errorMessage" class="mt-4 rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
          {{ errorMessage }}
        </div>

        <!-- Actions -->
        <div class="mt-6 space-y-3">
          <!-- Matched: Enter room -->
          <button
            v-if="ticket?.matchStatus === 'MATCHED'"
            class="w-full rounded-2xl border border-[rgba(240,219,168,0.32)] bg-[linear-gradient(135deg,var(--larp-gold)_0%,var(--larp-gold-strong)_100%)] px-4 py-4 text-base font-bold text-[#1f160a] shadow-[0_18px_36px_-24px_rgba(201,169,110,0.68)] transition hover:-translate-y-0.5 hover:brightness-105"
            @click="goToRoom"
          >
            ⚔️ 进入房间
          </button>

          <!-- Pending: Cancel -->
          <button
            v-if="!isTerminalStatus"
            :disabled="actionLoading"
            class="w-full rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 text-sm text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-gold)] disabled:cursor-not-allowed disabled:opacity-70"
            @click="handleCancel"
          >
            {{ actionLoading ? '取消中...' : '取消匹配' }}
          </button>

          <!-- Any status: Back to lobby -->
          <button
            class="w-full rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 text-sm text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-gold)]"
            @click="goBackToLobby"
          >
            返回大厅
          </button>
        </div>

        <!-- Back to script -->
        <p class="mt-4 text-center text-xs text-[var(--larp-text-muted)]">
          或者
          <button class="text-[var(--larp-gold)] underline underline-offset-2" @click="router.push(`/player/scripts/${ticket?.scriptId ?? ''}`)">
            返回剧本详情
          </button>
        </p>
      </div>
    </div>
  </div>
</template>
