<script setup lang="ts">
import type { PlayerScriptCard, PlayerScriptPageQuery } from '#/api/larp';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { getPlayerScriptPage } from '#/api/larp';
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
const errorMessage = ref('');
const scripts = ref<PlayerScriptCard[]>([]);
const total = ref(0);

const filters = reactive<PlayerScriptPageQuery>({
  keyword: larpStore.playerLobbyFilters.keyword,
  theme: larpStore.playerLobbyFilters.theme,
  playerCount: larpStore.playerLobbyFilters.playerCount,
  durationLevel: larpStore.playerLobbyFilters.durationLevel,
  pageNo: larpStore.playerLobbyFilters.pageNo ?? 1,
  pageSize: larpStore.playerLobbyFilters.pageSize ?? 10,
});

const currentMatchHint = computed(() => {
  if (larpStore.currentContext.ticketId) {
    return `当前有进行中的匹配票据 #${larpStore.currentContext.ticketId}`;
  }
  return '当前没有进行中的匹配，可从大厅直接进入剧本详情。';
});

async function loadScripts() {
  loading.value = true;
  errorMessage.value = '';
  larpStore.setPageStatus('playerLobby', 'LOADING');
  Object.assign(larpStore.playerLobbyFilters, filters);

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
    larpStore.setPageStatus('playerLobby', items.length > 0 ? 'READY' : 'EMPTY');
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '大厅剧本列表加载失败';
    larpStore.setPageStatus('playerLobby', 'ERROR');
  } finally {
    loading.value = false;
  }
}

function openScript(scriptId: PlayerScriptCard['scriptId']) {
  larpStore.updateCurrentContext({
    scriptId: String(scriptId),
  });
  router.push(`/player/scripts/${scriptId}`);
}

onMounted(() => {
  larpStore.markVisited('playerLobby');
  void loadScripts();
});
</script>

<template>
  <div class="min-h-full bg-[#f7f1e7] px-6 py-6 text-[#3c2a21]">
    <section
      class="rounded-[28px] border border-[#d7c1a1] bg-[linear-gradient(135deg,#fff8ee_0%,#f4e5cc_100%)] p-6 shadow-sm"
    >
      <div class="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
        <div class="space-y-2">
          <p class="text-sm uppercase tracking-[0.35em] text-[#8b5e34]">Player Lobby</p>
          <h1 class="text-3xl font-semibold">沉浸式国风剧本大厅</h1>
          <p class="max-w-3xl text-sm leading-6 text-[#6b4f3a]">
            围绕可匹配剧本浏览、筛选和进入匹配主链路。本轮仅实现大厅展示、详情跳转与匹配入口，不扩展创作台和 AI 互动。
          </p>
        </div>
        <div class="rounded-2xl border border-[#e4cfb2] bg-white/70 px-4 py-3 text-sm text-[#6b4f3a]">
          {{ currentMatchHint }}
        </div>
      </div>
    </section>

    <section class="mt-5 grid gap-4 rounded-[24px] border border-[#ead9c2] bg-white p-5 lg:grid-cols-[2fr_1fr_1fr_1fr_auto]">
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[#6b4f3a]">剧本关键字</span>
        <input
          v-model="filters.keyword"
          class="rounded-2xl border border-[#d8c5aa] bg-[#fffaf3] px-4 py-3 outline-none transition focus:border-[#8b5e34]"
          placeholder="输入剧本名称或简介关键字"
          type="text"
        />
      </label>
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[#6b4f3a]">题材</span>
        <select
          v-model="filters.theme"
          class="rounded-2xl border border-[#d8c5aa] bg-[#fffaf3] px-4 py-3 outline-none transition focus:border-[#8b5e34]"
        >
          <option value="">全部题材</option>
          <option value="国风悬疑">国风悬疑</option>
          <option value="国风志怪">国风志怪</option>
          <option value="国风群像">国风群像</option>
        </select>
      </label>
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[#6b4f3a]">人数</span>
        <select
          v-model="filters.playerCount"
          class="rounded-2xl border border-[#d8c5aa] bg-[#fffaf3] px-4 py-3 outline-none transition focus:border-[#8b5e34]"
        >
          <option :value="undefined">全部人数</option>
          <option :value="4">4人</option>
          <option :value="5">5人</option>
          <option :value="6">6人</option>
        </select>
      </label>
      <label class="flex flex-col gap-2 text-sm">
        <span class="font-medium text-[#6b4f3a]">时长</span>
        <select
          v-model="filters.durationLevel"
          class="rounded-2xl border border-[#d8c5aa] bg-[#fffaf3] px-4 py-3 outline-none transition focus:border-[#8b5e34]"
        >
          <option value="">全部时长</option>
          <option value="SHORT">短时</option>
          <option value="MEDIUM">中时</option>
          <option value="LONG">长时</option>
        </select>
      </label>
      <div class="flex items-end">
        <button
          class="w-full rounded-2xl bg-[#8b5e34] px-4 py-3 text-sm font-medium text-white transition hover:bg-[#734922]"
          type="button"
          @click="loadScripts"
        >
          {{ loading ? '加载中...' : '刷新大厅' }}
        </button>
      </div>
    </section>

    <section v-if="errorMessage" class="mt-4 rounded-2xl border border-[#e5b7b7] bg-[#fff3f3] px-4 py-3 text-sm text-[#a33a3a]">
      {{ errorMessage }}
    </section>

    <section class="mt-5 flex items-center justify-between text-sm text-[#6b4f3a]">
      <span>大厅共 {{ total }} 个可展示剧本样例</span>
      <span>当前页面状态：{{ larpStore.pageStatusMap.playerLobby }}</span>
    </section>

    <section class="mt-4 grid gap-4 md:grid-cols-2 xl:grid-cols-3">
      <article
        v-for="script in scripts"
        :key="script.scriptId"
        class="rounded-[24px] border border-[#ead9c2] bg-white p-5 shadow-sm"
      >
        <div class="flex items-start justify-between gap-3">
          <div>
            <p class="text-xs uppercase tracking-[0.32em] text-[#b18358]">{{ script.worldType }}</p>
            <h2 class="mt-2 text-xl font-semibold text-[#3c2a21]">{{ script.title }}</h2>
          </div>
          <span
            class="rounded-full px-3 py-1 text-xs font-medium"
            :class="script.matchAvailability ? 'bg-[#edf7ec] text-[#2f6b32]' : 'bg-[#fbeaea] text-[#a84848]'"
          >
            {{ script.matchAvailability ? '可匹配' : '待开放' }}
          </span>
        </div>

        <div class="mt-4 flex flex-wrap gap-2 text-xs">
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">{{ script.theme }}</span>
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">
            {{ script.playerCountMin }}-{{ script.playerCountMax }} 人
          </span>
          <span class="rounded-full bg-[#f6ede0] px-3 py-1 text-[#8b5e34]">
            {{ script.expectedDurationMinutes }} 分钟
          </span>
        </div>

        <div class="mt-5 flex items-center justify-between gap-3">
          <p class="text-sm text-[#6b4f3a]">点击匹配入口后会进入剧本详情页，并继续发起匹配。</p>
          <div class="flex items-center gap-2">
            <button
              :data-testid="`open-script-${script.scriptId}`"
              class="rounded-2xl border border-[#d8c5aa] bg-white px-4 py-2 text-sm font-medium text-[#6b4f3a] transition hover:border-[#8b5e34]"
              type="button"
              @click="openScript(script.scriptId)"
            >
              查看详情
            </button>
            <button
              :data-testid="`start-match-${script.scriptId}`"
              :disabled="!script.matchAvailability"
              class="rounded-2xl px-4 py-2 text-sm font-medium transition"
              :class="script.matchAvailability
                ? 'bg-[#3c2a21] text-white hover:bg-[#2f2119]'
                : 'cursor-not-allowed bg-[#e6d7c5] text-[#8c7a69]'"
              type="button"
              @click="openScript(script.scriptId)"
            >
              开始匹配
            </button>
          </div>
        </div>
      </article>
    </section>
  </div>
</template>
