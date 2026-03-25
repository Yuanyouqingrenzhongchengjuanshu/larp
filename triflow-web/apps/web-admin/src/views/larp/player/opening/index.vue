<script setup lang="ts">
import type { RoomOpeningVO } from '#/api/larp';

import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getRoomOpening } from '#/api/larp';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const errorMessage = ref('');
const opening = ref<RoomOpeningVO | null>(null);

async function loadOpening() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('playerOpening', 'LOADING');

  try {
    const result = await getRoomOpening(String(route.params.roomId ?? ''));
    opening.value = result;
    larpStore.updateCurrentContext({
      roomId: String(result.roomId),
      sessionId: String(result.sessionId),
      scriptId: String(result.scriptId),
    });
    larpStore.setPageStatus('playerOpening', 'PREPARE');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '开局上下文加载失败';
    larpStore.setPageStatus('playerOpening', 'ERROR');
  } finally {
    loading.value = false;
  }
}

function enterSession() {
  if (!opening.value) {
    return;
  }
  router.push(`/player/sessions/${opening.value.sessionId}`);
}

onMounted(() => {
  larpStore.markVisited('playerOpening');
  void loadOpening();
});
</script>

<template>
  <div class="min-h-full bg-[#f8f2e9] px-6 py-6 text-[#3c2a21]">
    <section v-if="opening" class="grid gap-5 xl:grid-cols-[1.4fr_1fr]">
      <article class="rounded-[28px] border border-[#dfcfb8] bg-white p-6 shadow-sm">
        <p class="text-xs uppercase tracking-[0.32em] text-[#a67a4b]">Opening Context</p>
        <h1 class="mt-2 text-3xl font-semibold">房间 {{ opening.roomId }} 已准备完成</h1>
        <p class="mt-4 text-sm leading-7 text-[#5f4533]">{{ opening.openingNarrative }}</p>

        <div class="mt-6 grid gap-3 md:grid-cols-3">
          <div class="rounded-2xl bg-[#fbf5ec] p-4">
            <p class="text-xs uppercase tracking-[0.28em] text-[#a67a4b]">Session</p>
            <p class="mt-3 text-xl font-semibold">{{ opening.sessionId }}</p>
          </div>
          <div class="rounded-2xl bg-[#fbf5ec] p-4">
            <p class="text-xs uppercase tracking-[0.28em] text-[#a67a4b]">Role</p>
            <p class="mt-3 text-xl font-semibold">{{ opening.assignedRole.roleName }}</p>
          </div>
          <div class="rounded-2xl bg-[#fbf5ec] p-4">
            <p class="text-xs uppercase tracking-[0.28em] text-[#a67a4b]">Stage</p>
            <p class="mt-3 text-xl font-semibold">{{ opening.currentStageId }}</p>
          </div>
        </div>

        <section class="mt-6 rounded-[24px] bg-[#fbf5ec] p-5">
          <h2 class="text-lg font-semibold">当前可见线索</h2>
          <div class="mt-3 flex flex-wrap gap-3">
            <span
              v-for="clue in opening.visibleClues"
              :key="clue.clueId"
              class="rounded-full bg-white px-4 py-2 text-sm text-[#6b4f3a]"
            >
              {{ clue.title }} · {{ clue.status }}
            </span>
          </div>
        </section>
      </article>

      <aside class="rounded-[28px] border border-[#dfcfb8] bg-[linear-gradient(180deg,#fffdf8_0%,#f5e8d4_100%)] p-6 shadow-sm">
        <p class="text-sm uppercase tracking-[0.28em] text-[#9a7145]">NPC Summary</p>
        <h2 class="mt-2 text-2xl font-semibold">进入剧情前的角色提示</h2>
        <div class="mt-5 space-y-3">
          <article
            v-for="npc in opening.npcSummaries"
            :key="npc.npcRoleId"
            class="rounded-2xl border border-[#ead9c2] bg-white px-4 py-4"
          >
            <p class="text-sm font-semibold">{{ npc.roleName }}</p>
            <p class="mt-2 text-sm leading-6 text-[#6b4f3a]">{{ npc.shortIntro }}</p>
          </article>
        </div>

        <button
          class="mt-5 w-full rounded-2xl bg-[#3c2a21] px-4 py-3 text-sm font-medium text-white transition hover:bg-[#2f2019]"
          type="button"
          @click="enterSession"
        >
          进入剧情
        </button>
      </aside>
    </section>

    <section
      v-else-if="loading"
      class="rounded-[28px] border border-[#dfcfb8] bg-white p-6 shadow-sm"
    >
      正在加载开局上下文...
    </section>

    <section
      v-else
      class="rounded-[28px] border border-[#e5b7b7] bg-[#fff6f6] p-6 shadow-sm text-[#a33a3a]"
    >
      {{ errorMessage || '房间开局上下文不存在。' }}
    </section>
  </div>
</template>
