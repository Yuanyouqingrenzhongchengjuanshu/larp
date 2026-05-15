<script setup lang="ts">
import type { PlayerActiveSessionVO, PlayerScriptCard, PlayerScriptPageQuery } from '#/api/larp/player';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { clearActivePlayerSession, getActivePlayerSession, getPlayerScriptPage } from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';

interface LobbyPageResponseFallback {
  items?: PlayerScriptCard[];
  records?: PlayerScriptCard[];
  total?: number;
  totalRow?: number;
}

const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const refreshing = ref(false);
const errorMessage = ref('');
const scripts = ref<PlayerScriptCard[]>([]);
const total = ref(0);
const ENDED_SESSION_STATUSES = new Set(['FINISHED', 'SETTLED', 'SETTLING']);

const filters = reactive<PlayerScriptPageQuery>({
  keyword: larpStore.playerLobbyFilters.keyword,
  theme: larpStore.playerLobbyFilters.theme,
  playerCount: larpStore.playerLobbyFilters.playerCount,
  durationLevel: larpStore.playerLobbyFilters.durationLevel,
  pageNo: larpStore.playerLobbyFilters.pageNo ?? 1,
  pageSize: larpStore.playerLobbyFilters.pageSize ?? 12,
});

// Quick return: if user has an active session, show prompt
const hasActiveSession = computed(() => !!larpStore.currentContext.sessionId);
const activeSessionUrl = computed(() =>
  hasActiveSession.value
    ? `/player/sessions/${larpStore.currentContext.sessionId}`
    : null
);

async function loadScripts() {
  if (refreshing.value) return;
  if (loading.value) {
    refreshing.value = true;
  }
  loading.value = true;
  errorMessage.value = '';

  try {
    const result = await getPlayerScriptPage(filters);
    const fallbackResult = result as LobbyPageResponseFallback;
    const items = Array.isArray(fallbackResult.items)
      ? fallbackResult.items
      : Array.isArray(fallbackResult.records)
        ? fallbackResult.records
        : [];

    scripts.value = items;
    total.value = Number(fallbackResult.total ?? fallbackResult.totalRow ?? items.length);
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '剧本列表加载失败';
  } finally {
    loading.value = false;
    refreshing.value = false;
  }
}

async function loadActiveSession() {
  try {
    const activeSession = await getActivePlayerSession();
    if (isEndedActiveSession(activeSession)) {
      applyActiveSessionContext(null);
      await clearActivePlayerSession();
      return;
    }
    applyActiveSessionContext(activeSession);
  } catch {
    applyActiveSessionContext(null);
  }
}

function isEndedActiveSession(activeSession: null | PlayerActiveSessionVO) {
  const status = activeSession?.sessionStatus?.trim().toUpperCase() ?? '';
  return ENDED_SESSION_STATUSES.has(status) || activeSession?.currentStageId === 'stage-ending';
}

function applyActiveSessionContext(activeSession: null | PlayerActiveSessionVO) {
  if (!activeSession?.sessionId) {
    larpStore.updateCurrentContext({
      roomId: '',
      sessionId: '',
    });
    return;
  }
  larpStore.updateCurrentContext({
    scriptId: String(activeSession.scriptId ?? ''),
    roomId: String(activeSession.roomId ?? ''),
    sessionId: String(activeSession.sessionId ?? ''),
  });
}

function openScript(scriptId: PlayerScriptCard['scriptId']) {
  larpStore.updateCurrentContext({ scriptId: String(scriptId) });
  router.push(`/player/scripts/${scriptId}`);
}

function goToActiveSession() {
  if (activeSessionUrl.value) {
    router.push(activeSessionUrl.value);
  }
}

async function clearActiveSession() {
  await clearActivePlayerSession();
  larpStore.resetCurrentContext();
}

function getStatusColor(available: boolean) {
  return available
    ? 'text-[var(--larp-success-text)] bg-[var(--larp-success-bg)]'
    : 'text-[var(--larp-danger-text)] bg-[var(--larp-danger-bg)]';
}

function getStatusText(available: boolean) {
  return available ? '可匹配' : '待开放';
}

onMounted(() => {
  larpStore.markVisited('playerLobby');
  void loadActiveSession();
  void loadScripts();
});
</script>

<template>
  <div class="min-h-full bg-[var(--larp-page-bg)] text-[var(--larp-text-primary)]">
    <!-- Header -->
    <section class="border-b border-[var(--larp-panel-border)] px-6 py-8">
      <div class="mx-auto max-w-7xl">
        <div class="flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p class="mb-1 text-xs uppercase tracking-[0.35em] text-[var(--larp-text-muted)]">Player Lobby</p>
            <h1 class="text-3xl font-bold text-[var(--larp-gold-strong)]">剧本大厅</h1>
            <p class="mt-2 max-w-2xl text-sm text-[var(--larp-text-secondary)]">
              浏览精品国风剧本，选中感兴趣的剧本后点击进入详情或直接发起匹配。
            </p>
          </div>

          <!-- Quick Return Card -->
          <div
            v-if="hasActiveSession"
            class="flex items-center gap-4 rounded-2xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-panel-bg-strong)] p-4"
          >
            <div class="flex items-center gap-3">
              <div class="flex h-10 w-10 items-center justify-center rounded-full bg-[var(--larp-gold-soft)] text-lg">
                🎮
              </div>
              <div>
                <p class="text-sm font-medium text-[var(--larp-text-primary)]">您有进行中的剧本</p>
                <p v-if="larpStore.currentContext.roomId" class="text-xs text-[var(--larp-text-secondary)]">
                  Room #{{ larpStore.currentContext.roomId }}
                </p>
                <p v-else class="text-xs text-[var(--larp-text-secondary)]">
                  可直接回到上次会话
                </p>
              </div>
            </div>
            <button
              class="rounded-xl bg-[var(--larp-gold)] px-4 py-2 text-sm font-medium text-[#0d0b09] transition hover:bg-[var(--larp-gold-strong)]"
              type="button"
              @click="goToActiveSession"
            >
              继续游戏
            </button>
            <button
              class="rounded-xl border border-[var(--larp-panel-border)] px-3 py-2 text-xs text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)]"
              type="button"
              @click="clearActiveSession"
            >
              清除入口
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- Filters -->
    <section class="border-b border-[var(--larp-panel-border)] px-6 py-5">
      <div class="mx-auto max-w-7xl">
        <div class="flex flex-wrap items-end gap-4 lg:grid lg:grid-cols-[2fr_1fr_1fr_1fr_auto]">
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">剧本搜索</span>
            <input
              v-model="filters.keyword"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2.5 text-sm text-[var(--larp-text-primary)] outline-none transition placeholder:text-[var(--larp-text-muted)] focus:border-[var(--larp-panel-border-strong)]"
              placeholder="搜索剧本名称..."
              type="text"
              @keyup.enter="loadScripts"
            />
          </label>
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">题材</span>
            <select
              v-model="filters.theme"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2.5 text-sm text-[var(--larp-text-primary)] outline-none transition focus:border-[var(--larp-panel-border-strong)]"
              @change="loadScripts"
            >
              <option value="">全部题材</option>
              <option value="国风悬疑">国风悬疑</option>
              <option value="国风志怪">国风志怪</option>
              <option value="国风群像">国风群像</option>
            </select>
          </label>
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">人数</span>
            <select
              v-model="filters.playerCount"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2.5 text-sm text-[var(--larp-text-primary)] outline-none transition focus:border-[var(--larp-panel-border-strong)]"
              @change="loadScripts"
            >
              <option :value="undefined">全部人数</option>
              <option :value="4">4人</option>
              <option :value="5">5人</option>
              <option :value="6">6人</option>
            </select>
          </label>
          <label class="flex flex-col gap-2 text-sm">
            <span class="font-medium text-[var(--larp-text-secondary)]">时长</span>
            <select
              v-model="filters.durationLevel"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-4 py-2.5 text-sm text-[var(--larp-text-primary)] outline-none transition focus:border-[var(--larp-panel-border-strong)]"
              @change="loadScripts"
            >
              <option value="">全部时长</option>
              <option value="SHORT">短时</option>
              <option value="MEDIUM">中时</option>
              <option value="LONG">长时</option>
            </select>
          </label>
          <button
            class="flex items-center gap-2 rounded-xl bg-[var(--larp-gold)] px-5 py-2.5 text-sm font-medium text-[#0d0b09] transition hover:bg-[var(--larp-gold-strong)]"
            type="button"
            :disabled="loading"
            @click="loadScripts"
          >
            <span v-if="loading || refreshing" class="inline-block animate-spin">⟳</span>
            <span>{{ loading ? '搜索中...' : '搜索' }}</span>
          </button>
        </div>
      </div>
    </section>

    <!-- Error -->
    <section v-if="errorMessage" class="mx-6 mt-5 rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]">
      {{ errorMessage }}
    </section>

    <!-- Results count -->
    <section class="mx-6 mt-6 flex items-center justify-between text-sm text-[var(--larp-text-secondary)]">
      <span>共 <strong class="text-[var(--larp-gold)]">{{ total }}</strong> 个剧本</span>
      <span v-if="filters.keyword || filters.theme || filters.playerCount || filters.durationLevel" class="text-xs">
        筛选条件已设置 · 点击搜索查看结果
      </span>
    </section>

    <!-- Script Cards Grid -->
    <section class="mx-6 mt-4 grid gap-4 pb-12 md:grid-cols-2 xl:grid-cols-3">
      <article
        v-for="script in scripts"
        :key="script.scriptId"
        class="group relative flex flex-col overflow-hidden rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-6 transition-all duration-300 hover:border-[var(--larp-panel-border-strong)] hover:shadow-[0_0_40px_-10px_rgba(201,169,110,0.14)]"
      >
        <!-- World type badge -->
        <div class="mb-3 flex items-center justify-between">
          <span class="text-xs uppercase tracking-widest text-[var(--larp-text-muted)]">
            {{ script.worldType }}
          </span>
          <span
            class="rounded-full px-2.5 py-1 text-xs font-medium"
            :class="getStatusColor(script.matchAvailability)"
          >
            {{ getStatusText(script.matchAvailability) }}
          </span>
        </div>

        <!-- Title -->
        <h2 class="mb-3 text-lg font-bold text-[var(--larp-text-primary)] transition-colors group-hover:text-[var(--larp-gold)]">
          {{ script.title }}
        </h2>

        <!-- Description -->
        <p class="mb-4 flex-1 text-sm leading-relaxed text-[var(--larp-text-secondary)]">
          {{ `${script.theme} · ${script.worldType} · 适合 ${script.playerCountMin}-${script.playerCountMax} 人体验。` }}
        </p>

        <!-- Tags -->
        <div class="mb-5 flex flex-wrap gap-2 text-xs">
          <span class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-1 text-[var(--larp-text-secondary)]">
            {{ script.theme }}
          </span>
          <span class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-1 text-[var(--larp-text-secondary)]">
            👥 {{ script.playerCountMin }}-{{ script.playerCountMax }} 人
          </span>
          <span class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-1 text-[var(--larp-text-secondary)]">
            ⏱ {{ script.expectedDurationMinutes }} 分钟
          </span>
        </div>

        <!-- Actions -->
        <div class="flex items-center gap-3 border-t border-[var(--larp-panel-border)] pt-4">
          <button
            class="flex-1 rounded-xl border border-[var(--larp-panel-border)] bg-transparent px-4 py-2.5 text-sm font-medium text-[var(--larp-gold)] transition hover:border-[var(--larp-panel-border-strong)] hover:bg-[var(--larp-gold-soft)]"
            type="button"
            @click="openScript(script.scriptId)"
          >
            查看详情
          </button>
          <button
            :data-testid="`start-match-${script.scriptId}`"
            :disabled="!script.matchAvailability"
            class="flex-1 rounded-xl px-4 py-2.5 text-sm font-medium transition"
            :class="script.matchAvailability
              ? 'bg-[var(--larp-gold)] text-[#0d0b09] hover:bg-[var(--larp-gold-strong)]'
              : 'cursor-not-allowed bg-[var(--larp-panel-bg-strong)] text-[var(--larp-text-muted)]'"
            type="button"
            @click="openScript(script.scriptId)"
          >
            {{ script.matchAvailability ? '开始匹配' : '暂不可匹配' }}
          </button>
        </div>
      </article>

      <!-- Empty state -->
      <div
        v-if="!loading && scripts.length === 0"
        class="col-span-full flex flex-col items-center justify-center py-16 text-center"
      >
        <div class="mb-4 text-5xl">📜</div>
        <p class="text-lg text-[var(--larp-text-secondary)]">暂未找到匹配的剧本</p>
        <p class="mt-1 text-sm text-[var(--larp-text-muted)]">试试调整筛选条件</p>
        <button
          class="mt-4 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-5 py-2.5 text-sm text-[var(--larp-gold)] transition hover:border-[var(--larp-panel-border-strong)]"
          type="button"
          @click="() => { filters.keyword = ''; filters.theme = ''; filters.playerCount = undefined; filters.durationLevel = undefined; loadScripts(); }"
        >
          清除筛选
        </button>
      </div>
    </section>
  </div>
</template>
