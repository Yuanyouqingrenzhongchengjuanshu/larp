<script setup lang="ts">
import type { MatchTicketCreateDTO, PlayerScriptDetail } from '#/api/larp';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { createMatchTicket, getPlayerScriptDetail } from '#/api/larp';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const submitting = ref(false);
const errorMessage = ref('');
const detail = ref<PlayerScriptDetail | null>(null);

const matchForm = reactive({
  experienceLevel: 'NEW_PLAYER',
  allowRelaxation: true,
  timeBudgetMinutes: 5,
});

const scriptId = computed(() => String(route.params.scriptId ?? ''));
const canStartMatch = computed(() => detail.value?.entryStatus === 'OPEN');

async function loadDetail() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('playerScriptDetail', 'LOADING');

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

async function startMatch() {
  if (!detail.value) {
    return;
  }

  submitting.value = true;
  errorMessage.value = '';
  const payload: MatchTicketCreateDTO = {
    scriptId: detail.value.scriptId,
    experienceLevel: matchForm.experienceLevel,
    allowRelaxation: matchForm.allowRelaxation,
    timeBudgetMinutes: matchForm.timeBudgetMinutes,
    clientRequestId: `web-player-${detail.value.scriptId}-${matchForm.experienceLevel}-${matchForm.allowRelaxation}`,
  };

  try {
    const ticket = await createMatchTicket(payload);
    larpStore.updateCurrentContext({
      scriptId: String(detail.value.scriptId),
      ticketId: String(ticket.ticketId),
    });
    router.push(`/player/matching/${ticket.ticketId}`);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '发起匹配失败';
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  larpStore.markVisited('playerScriptDetail');
  void loadDetail();
});
</script>

<template>
  <div class="min-h-full bg-[#f8f2e9] px-6 py-6 text-[#3c2a21]">
    <button
      class="mb-4 rounded-full border border-[#d9c6aa] bg-white px-4 py-2 text-sm text-[#6b4f3a]"
      type="button"
      @click="router.push('/player/lobby')"
    >
      返回大厅
    </button>

    <section v-if="detail" class="grid gap-5 xl:grid-cols-[1.6fr_1fr]">
      <article class="rounded-[28px] border border-[#dfcfb8] bg-white p-6 shadow-sm">
        <p class="text-xs uppercase tracking-[0.32em] text-[#a67a4b]">{{ detail.worldType }}</p>
        <h1 class="mt-2 text-3xl font-semibold">{{ detail.title }}</h1>
        <div class="mt-4 flex flex-wrap gap-2 text-xs">
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">{{ detail.theme }}</span>
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">
            {{ detail.playerCountMin }}-{{ detail.playerCountMax }} 人
          </span>
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">
            {{ detail.expectedDurationMinutes }} 分钟
          </span>
          <span
            class="rounded-full px-3 py-1"
            :class="detail.entryStatus === 'OPEN' ? 'bg-[#edf7ec] text-[#2f6b32]' : 'bg-[#fbeaea] text-[#a84848]'"
          >
            {{ detail.entryStatus === 'OPEN' ? '可进入匹配' : '暂不可匹配' }}
          </span>
        </div>
        <p class="mt-5 text-sm leading-7 text-[#5f4533]">{{ detail.summary }}</p>

        <section class="mt-6 rounded-[24px] bg-[#fbf5ec] p-5">
          <h2 class="text-lg font-semibold">匹配说明</h2>
          <ul class="mt-3 space-y-2 text-sm text-[#6b4f3a]">
            <li v-for="note in detail.matchingNotes" :key="note" class="rounded-2xl bg-white px-4 py-3">
              {{ note }}
            </li>
          </ul>
        </section>
      </article>

      <aside class="rounded-[28px] border border-[#dfcfb8] bg-[linear-gradient(180deg,#fffdf8_0%,#f5e8d4_100%)] p-6 shadow-sm">
        <p class="text-sm uppercase tracking-[0.28em] text-[#9a7145]">Start Matching</p>
        <h2 class="mt-2 text-2xl font-semibold">发起主链路匹配</h2>
        <p class="mt-3 text-sm leading-6 text-[#6b4f3a]">
          当前表单只保留本轮 Build 必需字段，用于验证等待策略、成功成局和失败回退。
        </p>

        <div class="mt-5 space-y-4">
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium">经验等级</span>
            <select
              v-model="matchForm.experienceLevel"
              class="rounded-2xl border border-[#d7c1a1] bg-white px-4 py-3 outline-none transition focus:border-[#8b5e34]"
            >
              <option value="NEW_PLAYER">NEW_PLAYER</option>
              <option value="REGULAR">REGULAR</option>
              <option value="MASTER">MASTER</option>
            </select>
          </label>

          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium">可接受等待时长（分钟）</span>
            <input
              v-model.number="matchForm.timeBudgetMinutes"
              class="rounded-2xl border border-[#d7c1a1] bg-white px-4 py-3 outline-none transition focus:border-[#8b5e34]"
              min="1"
              type="number"
            />
          </label>

          <label class="flex items-center gap-3 rounded-2xl border border-[#ead9c2] bg-white px-4 py-3 text-sm">
            <input v-model="matchForm.allowRelaxation" type="checkbox" />
            <span>允许等待阶段放宽软因子</span>
          </label>
        </div>

        <p v-if="errorMessage" class="mt-4 rounded-2xl border border-[#e5b7b7] bg-[#fff3f3] px-4 py-3 text-sm text-[#a33a3a]">
          {{ errorMessage }}
        </p>

        <button
          data-testid="start-match"
          :disabled="submitting || !canStartMatch"
          class="mt-5 w-full rounded-2xl px-4 py-3 text-sm font-medium transition"
          :class="canStartMatch
            ? 'bg-[#3c2a21] text-white hover:bg-[#2e2019]'
            : 'cursor-not-allowed bg-[#e8dbc9] text-[#8c7a69]'"
          type="button"
          @click="startMatch"
        >
          {{ submitting ? '创建匹配票据中...' : '开始匹配' }}
        </button>

        <p class="mt-3 text-xs leading-5 text-[#7a624e]">
          推荐验证方式：进入“可验证成功样例”查看匹配成功，再返回大厅进入“可验证失败样例”观察失败回退提示。
        </p>
      </aside>
    </section>

    <section
      v-else-if="loading"
      class="rounded-[28px] border border-[#dfcfb8] bg-white p-6 shadow-sm"
    >
      正在加载剧本详情...
    </section>

    <section
      v-else
      class="rounded-[28px] border border-[#e5b7b7] bg-[#fff6f6] p-6 shadow-sm text-[#a33a3a]"
    >
      {{ errorMessage || '未找到剧本详情。' }}
    </section>
  </div>
</template>
