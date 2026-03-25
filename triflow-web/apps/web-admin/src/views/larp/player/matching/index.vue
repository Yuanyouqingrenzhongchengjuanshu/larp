<script setup lang="ts">
import type { MatchTicketVO } from '#/api/larp';

import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { cancelMatchTicket, getMatchTicketDetail } from '#/api/larp';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const actionLoading = ref(false);
const errorMessage = ref('');
const ticket = ref<MatchTicketVO | null>(null);

const ticketId = computed(() => String(route.params.ticketId ?? ''));
const isTerminalStatus = computed(() =>
  ['MATCHED', 'FAILED', 'CANCELLED'].includes(ticket.value?.matchStatus ?? ''),
);

const stageMessage = computed(() => {
  switch (ticket.value?.matchStatus) {
    case 'PENDING_MATCH':
      return '当前处于排队中，系统会先按剧本人数和体验质量生成候选局。';
    case 'CANDIDATE_READY':
      return '已找到候选局，正在补满并准备进入开局环节。';
    case 'MATCHED':
      return '已满足成局条件，可以前往开局页查看角色和开场信息。';
    case 'FAILED':
      return '当前轮匹配已结束，请根据回退建议重新选择剧本或重新入队。';
    case 'CANCELLED':
      return '当前匹配已取消，可返回大厅重新开始。';
    default:
      return '等待获取匹配状态。';
  }
});

async function loadTicket() {
  loading.value = true;
  errorMessage.value = '';

  try {
    const result = await getMatchTicketDetail(ticketId.value);
    ticket.value = result;
    larpStore.updateCurrentContext({
      ticketId: ticketId.value,
      roomId: result.candidateRoomId ? String(result.candidateRoomId) : '',
    });
    larpStore.setPageStatus('playerMatching', result.matchStatus as never);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '匹配状态获取失败';
    larpStore.setPageStatus('playerMatching', 'ERROR');
  } finally {
    loading.value = false;
  }
}

async function handleCancel() {
  actionLoading.value = true;
  errorMessage.value = '';
  try {
    ticket.value = await cancelMatchTicket(ticketId.value);
    larpStore.setPageStatus('playerMatching', ticket.value.matchStatus as never);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '取消匹配失败';
  } finally {
    actionLoading.value = false;
  }
}

function goToRoom() {
  if (!ticket.value?.candidateRoomId) {
    return;
  }
  router.push(`/player/rooms/${ticket.value.candidateRoomId}/opening`);
}

onMounted(() => {
  larpStore.markVisited('playerMatching');
  larpStore.updateCurrentContext({ ticketId: ticketId.value });
  void loadTicket();
});
</script>

<template>
  <div class="min-h-full bg-[#f5efe6] px-6 py-6 text-[#38261f]">
    <section class="rounded-[28px] border border-[#dcc8aa] bg-white p-6 shadow-sm">
      <div class="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div class="space-y-2">
          <p class="text-xs uppercase tracking-[0.32em] text-[#9c7144]">Match Queue</p>
          <h1 class="text-3xl font-semibold">队列状态与结果返回</h1>
          <p class="max-w-3xl text-sm leading-6 text-[#6b4f3a]">
            本页聚焦等待阶段、成局结果、失败回退和房间跳转。为了便于验证，当前通过显式刷新来推进状态变化。
          </p>
        </div>
        <div class="rounded-2xl bg-[#f9f1e3] px-4 py-3 text-sm text-[#6b4f3a]">
          当前票据：#{{ ticketId }}
        </div>
      </div>
    </section>

    <section v-if="errorMessage" class="mt-4 rounded-2xl border border-[#e5b7b7] bg-[#fff3f3] px-4 py-3 text-sm text-[#a33a3a]">
      {{ errorMessage }}
    </section>

    <section v-if="ticket" class="mt-5 grid gap-5 xl:grid-cols-[1.4fr_1fr]">
      <article class="rounded-[28px] border border-[#dcc8aa] bg-white p-6 shadow-sm">
        <div class="flex flex-wrap items-center gap-3">
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-xs text-[#8b5e34]">票据 #{{ ticket.ticketId }}</span>
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-xs text-[#8b5e34]">剧本 {{ ticket.scriptId }}</span>
          <span class="rounded-full bg-[#3c2a21] px-3 py-1 text-xs text-white">{{ ticket.matchStatus }}</span>
        </div>
        <h2 class="mt-5 text-2xl font-semibold">当前阶段：{{ ticket.waitStage }}</h2>
        <p class="mt-3 text-sm leading-6 text-[#5f4533]">{{ stageMessage }}</p>

        <div class="mt-6 grid gap-3 md:grid-cols-2">
          <div class="rounded-2xl bg-[#fbf5ec] p-4">
            <p class="text-xs uppercase tracking-[0.28em] text-[#a67a4b]">Estimated Wait</p>
            <p class="mt-3 text-2xl font-semibold">{{ ticket.estimatedWaitSeconds ?? '待确认' }}</p>
            <p class="mt-1 text-sm text-[#6b4f3a]">秒</p>
          </div>
          <div class="rounded-2xl bg-[#fbf5ec] p-4">
            <p class="text-xs uppercase tracking-[0.28em] text-[#a67a4b]">Candidate Room</p>
            <p class="mt-3 text-2xl font-semibold">
              {{ ticket.candidateRoomId ?? ticket.currentCandidateId ?? '尚未生成' }}
            </p>
            <p class="mt-1 text-sm text-[#6b4f3a]">
              {{ ticket.currentCandidateId ? '候选局已生成' : '等待候选局' }}
            </p>
          </div>
        </div>

        <section class="mt-6 rounded-[24px] bg-[#fbf5ec] p-5">
          <h3 class="text-lg font-semibold">系统建议</h3>
          <p v-if="ticket.fallbackSuggestion" class="mt-3 rounded-2xl bg-white px-4 py-3 text-sm text-[#6b4f3a]">
            {{ ticket.fallbackSuggestion }}
          </p>
          <ul class="mt-3 space-y-2 text-sm text-[#6b4f3a]">
            <li
              v-for="suggestion in ticket.suggestions || []"
              :key="suggestion"
              class="rounded-2xl bg-white px-4 py-3"
            >
              {{ suggestion }}
            </li>
          </ul>
        </section>
      </article>

      <aside class="rounded-[28px] border border-[#dcc8aa] bg-[linear-gradient(180deg,#fffdf8_0%,#f3e2c9_100%)] p-6 shadow-sm">
        <p class="text-sm uppercase tracking-[0.28em] text-[#9c7144]">Actions</p>
        <h2 class="mt-2 text-2xl font-semibold">匹配操作</h2>
        <p class="mt-3 text-sm leading-6 text-[#6b4f3a]">
          当前主链路支持手动刷新、取消匹配，以及在成局后跳转到开局页。
        </p>

        <div class="mt-5 space-y-3">
          <button
            class="w-full rounded-2xl bg-[#3c2a21] px-4 py-3 text-sm font-medium text-white transition hover:bg-[#2f2019]"
            type="button"
            @click="loadTicket"
          >
            {{ loading ? '刷新中...' : '刷新状态' }}
          </button>

          <button
            v-if="ticket.matchStatus === 'MATCHED'"
            data-testid="enter-room"
            class="w-full rounded-2xl bg-[#8b5e34] px-4 py-3 text-sm font-medium text-white transition hover:bg-[#75481f]"
            type="button"
            @click="goToRoom"
          >
            进入房间
          </button>

          <button
            v-if="!isTerminalStatus"
            class="w-full rounded-2xl border border-[#d8c5aa] bg-white px-4 py-3 text-sm font-medium text-[#6b4f3a] transition hover:border-[#8b5e34]"
            type="button"
            @click="handleCancel"
          >
            {{ actionLoading ? '取消中...' : '取消匹配' }}
          </button>

          <button
            class="w-full rounded-2xl border border-[#d8c5aa] bg-white px-4 py-3 text-sm font-medium text-[#6b4f3a] transition hover:border-[#8b5e34]"
            type="button"
            @click="router.push('/player/lobby')"
          >
            返回大厅
          </button>
        </div>
      </aside>
    </section>

    <section
      v-else-if="loading"
      class="mt-5 rounded-[28px] border border-[#dcc8aa] bg-white p-6 shadow-sm"
    >
      正在加载匹配状态...
    </section>
  </div>
</template>
