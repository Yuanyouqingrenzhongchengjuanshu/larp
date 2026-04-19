<script setup lang="ts">
import type { RoomOpeningVO } from '#/api/larp/player';

import { onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getRoomOpening } from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const errorMessage = ref('');
const opening = ref<RoomOpeningVO | null>(null);
const guidanceExpanded = ref(true);

const ACTION_LABELS: Record<string, string> = {
  SPEAK: '说话',
  INSPECT: '调查',
  USE_CLUE: '使用线索',
};

async function loadOpening() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('playerOpening', 'LOADING');

  // Retry up to 3 times with 1.5s delay to handle server-side creation lag
  const MAX_RETRIES = 3;
  let lastError: Error | null = null;

  for (let attempt = 1; attempt <= MAX_RETRIES; attempt++) {
    try {
      const result = await getRoomOpening(String(route.params.roomId ?? ''));
      opening.value = result;
      larpStore.updateCurrentContext({
        roomId: String(result.roomId),
        sessionId: String(result.sessionId),
        scriptId: String(result.scriptId),
      });
      larpStore.setPageStatus('playerOpening', 'PREPARE');
      loading.value = false;
      return;
    } catch (error) {
      lastError = error instanceof Error ? error : new Error(String(error));
      if (attempt < MAX_RETRIES) {
        await new Promise(resolve => setTimeout(resolve, 1500));
      }
    }
  }

  errorMessage.value = lastError?.message ?? '开局上下文加载失败';
  larpStore.setPageStatus('playerOpening', 'ERROR');
  loading.value = false;
}

function enterSession() {
  if (!opening.value) return;
  router.push(`/player/sessions/${opening.value.sessionId}`);
}

function goLobby() {
  router.push('/player/lobby');
}

onMounted(() => {
  larpStore.markVisited('playerOpening');
});

watch(() => String(route.params.roomId ?? ''), (nextRoomId, previousRoomId) => {
  if (!nextRoomId || nextRoomId === previousRoomId) {
    return;
  }
  opening.value = null;
  errorMessage.value = '';
  void loadOpening();
}, { immediate: true });

onUnmounted(() => {
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg-deep)] px-6 py-6 text-[var(--larp-text-primary)]">
    <!-- Back to lobby -->
    <button
      class="mb-4 flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2 text-sm text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-text-primary)]"
      type="button"
      @click="goLobby"
    >
      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7"/></svg>
      返回大厅
    </button>

    <!-- Loading state -->
    <section
      v-if="loading"
      class="flex h-64 flex-col items-center justify-center gap-4 rounded-3xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)]"
    >
      <div class="h-10 w-10 animate-spin rounded-full border-2 border-[var(--larp-gold-strong)] border-t-transparent"></div>
      <p class="text-sm text-[var(--larp-text-secondary)]">正在加载开局上下文...</p>
    </section>

    <!-- Error state -->
    <section
      v-else-if="errorMessage"
      class="rounded-3xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] p-8 text-center"
    >
      <div class="mb-4 text-4xl">⚠️</div>
      <p class="text-lg font-medium text-[var(--larp-danger-text)]">{{ errorMessage }}</p>
      <div class="mt-6 flex justify-center gap-4">
        <button
          class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-6 py-3 text-sm text-[var(--larp-gold)] transition hover:border-[var(--larp-panel-border-strong)]"
          type="button"
          @click="loadOpening"
        >
          重试
        </button>
        <button
          class="rounded-xl bg-[var(--larp-danger-text)] px-6 py-3 text-sm text-[#f5e6c8] transition hover:brightness-110"
          type="button"
          @click="goLobby"
        >
          返回大厅
        </button>
      </div>
    </section>

    <!-- Main content -->
    <section v-else-if="opening" class="grid gap-5 xl:grid-cols-[1.4fr_1fr]">
      <!-- Left: Opening narrative -->
      <article class="rounded-3xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-6">
        <!-- Decorative top -->
        <div class="mb-4 flex items-center gap-3">
          <div class="h-px flex-1 bg-gradient-to-r from-transparent to-[var(--larp-panel-border-strong)]"></div>
          <span class="text-xs uppercase tracking-widest text-[var(--larp-text-muted)]">开局剧本</span>
          <div class="h-px flex-1 bg-gradient-to-l from-transparent to-[var(--larp-panel-border-strong)]"></div>
        </div>

        <h1 class="mt-4 text-2xl font-bold text-[var(--larp-text-primary)]">
          房间 #{{ opening.roomId }} · 即将开始
        </h1>

        <p class="mt-5 leading-8 text-[var(--larp-text-primary)]">{{ opening.openingNarrative }}</p>

        <!-- Stats grid -->
        <div class="mt-6 grid grid-cols-3 gap-3">
          <div class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4 text-center">
            <p class="text-xs text-[var(--larp-text-muted)]">Session</p>
            <p class="mt-1 font-mono text-sm text-[var(--larp-gold)]">#{{ opening.sessionId }}</p>
          </div>
          <div class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4 text-center">
            <p class="text-xs text-[var(--larp-text-muted)]">我的角色</p>
            <p class="mt-1 text-sm font-semibold text-[var(--larp-text-primary)]">{{ opening.assignedRole?.roleName ?? '--' }}</p>
          </div>
          <div class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4 text-center">
            <p class="text-xs text-[var(--larp-text-muted)]">当前阶段</p>
            <p class="mt-1 text-sm font-semibold text-[var(--larp-text-primary)]">
              {{ opening.currentStageName || opening.currentStageId }}
            </p>
          </div>
        </div>

        <!-- Visible clues -->
        <div class="mt-6 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5">
          <h3 class="text-sm font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">当前可见线索</h3>
          <div v-if="opening.visibleClues && opening.visibleClues.length > 0" class="mt-3 flex flex-wrap gap-2">
            <span
              v-for="clue in opening.visibleClues"
              :key="clue.clueId"
              class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-1 text-xs text-[var(--larp-gold)]"
            >
              🔍 {{ clue.title }}
            </span>
          </div>
          <p v-else class="mt-3 text-sm text-[var(--larp-text-muted)]">暂无已知线索</p>
        </div>

        <div
          v-if="opening.stageGuidance"
          class="mt-6 overflow-hidden rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold-soft)]"
        >
          <button
            class="flex w-full items-center justify-between px-5 py-4 text-left"
            type="button"
            @click="guidanceExpanded = !guidanceExpanded"
          >
            <div>
              <h3 class="text-sm font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">开局行动建议</h3>
              <p class="mt-1 text-sm text-[var(--larp-text-primary)]">{{ opening.stageGuidance.objective }}</p>
            </div>
            <span
              class="text-xs text-[var(--larp-text-muted)] transition-transform duration-200"
              :class="guidanceExpanded ? 'rotate-180' : ''"
            >
              ▼
            </span>
          </button>

          <div
            v-show="guidanceExpanded"
            class="space-y-4 border-t border-[var(--larp-panel-border-strong)] px-5 py-4"
          >
            <div v-if="opening.stageGuidance.nextStepHint">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">下一步建议</p>
              <p class="mt-2 text-sm leading-6 text-[var(--larp-text-primary)]">{{ opening.stageGuidance.nextStepHint }}</p>
            </div>

            <div v-if="opening.stageGuidance.suggestedActions?.length">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">推荐动作</p>
              <div class="mt-2 flex flex-wrap gap-2">
                <span
                  v-for="action in opening.stageGuidance.suggestedActions"
                  :key="action"
                  class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-text-primary)]"
                >
                  {{ ACTION_LABELS[action] ?? action }}
                </span>
              </div>
            </div>

            <div v-if="opening.stageGuidance.suggestedTargets?.length">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">推荐对象</p>
              <div class="mt-2 flex flex-wrap gap-2">
                <span
                  v-for="target in opening.stageGuidance.suggestedTargets"
                  :key="target"
                  class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-text-primary)]"
                >
                  {{ target }}
                </span>
              </div>
            </div>
          </div>
        </div>

        <div class="mt-6 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-5">
          <h3 class="text-sm font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">我的角色信息</h3>
          <p v-if="opening.assignedRole?.publicSetting" class="mt-3 text-sm leading-7 text-[var(--larp-text-primary)]">
            {{ opening.assignedRole.publicSetting }}
          </p>
          <div v-if="opening.assignedRole?.privateSetting" class="mt-4 rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold-soft)] px-4 py-4">
            <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">私密信息</p>
            <p class="mt-2 text-sm leading-7 text-[var(--larp-text-primary)]">{{ opening.assignedRole.privateSetting }}</p>
          </div>
          <p v-if="opening.assignedRole?.speakingStyle" class="mt-3 text-xs text-[var(--larp-text-muted)]">
            发言风格：{{ opening.assignedRole.speakingStyle }}
          </p>
          <p v-if="opening.assignedRole?.camp" class="mt-2 text-xs text-[var(--larp-text-muted)]">
            所属阵营：{{ opening.assignedRole.camp }}
          </p>
          <div v-if="opening.assignedRole?.goals?.length" class="mt-4">
            <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">开局目标</p>
            <ul class="mt-2 space-y-1">
              <li v-for="goal in opening.assignedRole.goals" :key="goal" class="text-sm leading-6 text-[var(--larp-text-primary)]">- {{ goal }}</li>
            </ul>
          </div>
        </div>
      </article>

      <!-- Right: NPC summaries -->
      <aside class="rounded-3xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-6">
        <!-- Decorative top -->
        <div class="mb-4 flex items-center gap-3">
          <div class="h-px flex-1 bg-gradient-to-r from-transparent to-[var(--larp-panel-border-strong)]"></div>
          <span class="text-xs uppercase tracking-widest text-[var(--larp-text-muted)]">角色提示</span>
          <div class="h-px flex-1 bg-gradient-to-l from-transparent to-[var(--larp-panel-border-strong)]"></div>
        </div>

        <h2 class="mt-4 text-xl font-bold text-[var(--larp-text-primary)]">即将登场的角色</h2>
        <p class="mt-1 text-sm text-[var(--larp-text-secondary)]">进入剧情前了解各方势力，以及你可以向哪些 NPC 追问口供、线索与阶段推进信息。</p>

        <div class="mt-5 space-y-3">
          <article
            v-for="npc in opening.npcSummaries"
            :key="npc.npcRoleId"
            class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4"
          >
            <div class="flex items-center gap-2">
              <div class="flex h-8 w-8 items-center justify-center rounded-full bg-[var(--larp-gold-soft)] text-sm">🎭</div>
              <p class="text-sm font-semibold text-[var(--larp-text-primary)]">{{ npc.roleName }}</p>
            </div>
            <p class="mt-2 text-xs leading-relaxed text-[var(--larp-text-secondary)]">{{ npc.shortIntro }}</p>
          </article>
        </div>

        <!-- Enter session button -->
        <button
          class="mt-6 w-full rounded-2xl bg-gradient-to-b from-[var(--larp-gold)] to-[var(--larp-gold-strong)] px-4 py-4 text-base font-bold text-[#1f160a] shadow-lg shadow-black/30 transition hover:brightness-105"
          type="button"
          @click="enterSession"
        >
          ⚔️ 进入剧情
        </button>

        <p class="mt-3 text-center text-xs text-[var(--larp-text-muted)]">
          点击后将正式开始你的剧本杀体验
        </p>
      </aside>
    </section>

    <!-- No data -->
    <section
      v-else
      class="flex h-64 flex-col items-center justify-center gap-4 rounded-3xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)]"
    >
      <div class="text-4xl">📜</div>
      <p class="text-sm text-[var(--larp-text-secondary)]">暂无开局数据</p>
      <button
        class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-5 py-2 text-sm text-[var(--larp-gold)] transition hover:border-[var(--larp-panel-border-strong)]"
        type="button"
        @click="goLobby"
      >
        返回大厅
      </button>
    </section>
  </div>
</template>
