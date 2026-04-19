<script setup lang="ts">
import { computed, onMounted } from 'vue';

import { useAccessStore } from '@vben/stores';

import { useLarpStore } from '#/store/larp';

import { canViewLarpAdminReview } from './home-actions';

const larpStore = useLarpStore();
const accessStore = useAccessStore();

onMounted(() => {
  larpStore.markVisited('larpHome');
});

function navigateTo(path: string) {
  // Full page navigation to ensure route guard re-initializes properly
  // (backend access mode needs fresh route generation per page load)
  window.location.href = path;
}

interface HomeFeature {
  accent: string;
  actionLabel: string;
  actionTo: string;
  border: string;
  color: string;
  desc: string;
  icon: string;
  lightBg: string;
  requiresAdminReview?: boolean;
  role: string;
  tagline: string;
}

const features: HomeFeature[] = [
  {
    role: '玩家',
    tagline: '踏入沉浸式国风世界',
    desc: '从大厅浏览精品剧本，通过智能匹配找到对手，沉浸在 AI 驱动的动态剧情中。',
    icon: '🎭',
    color: '#c0392b',
    lightBg: '#fdf2f2',
    border: '#f5c6c6',
    actionLabel: '进入玩家大厅',
    actionTo: '/player/lobby',
    accent: '玩家端',
  },
  {
    role: '创作者',
    tagline: '用 AI 辅助剧本创作',
    desc: '借助 AI 辅助生成剧情、完善角色设定、编辑线索与分支，一站式完成剧本从构思到发布。',
    icon: '✒️',
    color: '#27ae60',
    lightBg: '#f2fdf7',
    border: '#c6f5d0',
    actionLabel: '进入创作台',
    actionTo: '/creator/scripts',
    accent: '创作端',
  },
  {
    role: '治理者',
    tagline: '守护剧本杀内容生态',
    desc: '审核新提交的剧本，监控游戏会话中的风险事件，保障平台内容安全与玩家体验。',
    icon: '🛡️',
    color: '#2980b9',
    lightBg: '#f2f8fd',
    border: '#c6def5',
    actionLabel: '进入审核队列',
    actionTo: '/admin/review-queue',
    accent: '系统管理',
    requiresAdminReview: true,
  },
];

const visibleFeatures = computed(() =>
  features.filter(
    feature =>
      !feature.requiresAdminReview
      || canViewLarpAdminReview(accessStore.accessCodes),
  ),
);
</script>

<template>
  <div class="relative min-h-full overflow-hidden bg-[var(--larp-page-bg)]">
    <!-- Atmospheric background layers -->
    <div class="pointer-events-none absolute inset-0">
      <!-- Top gradient fade -->
      <div class="absolute inset-0 bg-gradient-to-b from-[var(--larp-page-bg)] via-transparent to-[var(--larp-page-bg)] opacity-60" />
      <!-- Decorative ink wash overlay -->
      <div
        class="absolute inset-0 opacity-[0.04]"
        style="background-image: radial-gradient(ellipse 80% 50% at 50% -10%, #c9a96e 0%, transparent 60%), radial-gradient(ellipse 60% 40% at 20% 60%, #8b4513 0%, transparent 50%), radial-gradient(ellipse 50% 50% at 80% 80%, #654321 0%, transparent 50%);"
      />
      <!-- Subtle noise texture -->
      <div
        class="absolute inset-0 opacity-[0.03]"
        style="background-image: url(\&quot;data:image/svg+xml,%3Csvg viewBox='0 0 256 256' xmlns='http://www.w3.org/2000/svg'%3E%3Cfilter id='noise'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23noise)'/%3E%3C/svg%3E\&quot;);"
      />
    </div>

    <!-- Hero Section -->
    <section class="relative z-10 px-6 pt-20 pb-16 text-center">
      <!-- Decorative top divider -->
      <div class="mb-8 flex items-center justify-center gap-4">
        <div class="h-px w-16 bg-gradient-to-r from-transparent to-[#c9a96e]/40" />
        <span class="text-xs uppercase tracking-[0.4em] text-[var(--larp-text-muted)]">Immersive Experience</span>
        <div class="h-px w-16 bg-gradient-to-l from-transparent to-[#c9a96e]/40" />
      </div>

      <h1 class="text-5xl font-bold tracking-tight">
        <span class="bg-gradient-to-b from-[#e8d5a3] via-[#c9a96e] to-[#8b6914] bg-clip-text text-transparent">
          沉浸式国风剧本杀
        </span>
      </h1>
      <p class="mt-4 text-lg text-[var(--larp-text-secondary)]">
        融合 AI 动态剧情 · 智能角色扮演 · 沉浸式国风世界观
      </p>

      <!-- Decorative separator -->
      <div class="mt-10 flex items-center justify-center gap-3">
        <div class="h-px w-24 bg-gradient-to-r from-transparent to-[#c9a96e]/30" />
        <div class="flex h-1.5 w-1.5 items-center justify-center rounded-full border border-[#c9a96e]/30">
          <div class="h-0.5 w-0.5 rounded-full bg-[#c9a96e]/50" />
        </div>
        <div class="h-px w-24 bg-gradient-to-l from-transparent to-[#c9a96e]/30" />
      </div>
    </section>

    <!-- Three Role Cards -->
    <section class="relative z-10 px-6 pb-16">
      <div class="mx-auto max-w-6xl">
        <div class="grid gap-6 md:grid-cols-3">
          <article
            v-for="feature in visibleFeatures"
            :key="feature.role"
            class="group relative flex flex-col overflow-hidden rounded-2xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-8 transition-all duration-500 hover:border-[var(--larp-panel-border-strong)] hover:shadow-[0_0_60px_-15px_rgba(201,169,110,0.15)]"
          >
            <!-- Top accent line -->
            <div
              class="absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-current to-transparent opacity-0 transition-opacity duration-500 group-hover:opacity-40"
              :style="{ color: feature.color }"
            />

            <!-- Icon -->
            <div
              class="mb-5 flex h-14 w-14 items-center justify-center rounded-xl text-3xl transition-transform duration-300 group-hover:scale-110"
              :style="{ backgroundColor: feature.lightBg, borderColor: feature.border }"
            >
              {{ feature.icon }}
            </div>

            <!-- Badge -->
            <div
              class="mb-4 self-start rounded-full border px-3 py-1 text-xs font-medium"
              :style="{ color: feature.color, borderColor: feature.border, backgroundColor: feature.lightBg }"
            >
              {{ feature.accent }}
            </div>

            <!-- Content -->
            <h3 class="mb-3 text-xl font-bold text-[var(--larp-text-primary)]">{{ feature.tagline }}</h3>
            <p class="mb-8 flex-1 text-sm leading-relaxed text-[var(--larp-text-secondary)]">{{ feature.desc }}</p>

            <!-- Action -->
            <button
              class="group/btn relative flex items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-medium transition-all duration-300"
              :style="{
                backgroundColor: feature.color + '15',
                borderColor: feature.color + '40',
                color: feature.color,
              }"
              @click="navigateTo(feature.actionTo)"
            >
              <span>{{ feature.actionLabel }}</span>
              <span
                class="transition-transform duration-300 group-hover/btn:translate-x-1"
              >
                →
              </span>
            </button>
          </article>
        </div>
      </div>
    </section>

    <!-- Platform Highlights -->
    <section class="relative z-10 px-6 pb-20">
      <div class="mx-auto max-w-6xl">
        <div class="rounded-2xl border border-[var(--larp-panel-border)] bg-gradient-to-b from-[var(--larp-panel-bg-strong)] to-[var(--larp-page-bg)] p-10">
          <div class="mb-8 text-center">
            <h2 class="text-2xl font-bold text-[var(--larp-text-primary)]">平台核心能力</h2>
            <p class="mt-2 text-sm text-[var(--larp-text-secondary)]">基于 AI 技术构建的下一代剧本杀体验</p>
          </div>

          <div class="grid gap-8 md:grid-cols-2 lg:grid-cols-4">
            <div class="text-center">
              <div class="mb-3 text-3xl">🧠</div>
              <h4 class="mb-1 font-semibold text-[var(--larp-gold)]">AI 动态剧情</h4>
              <p class="text-xs leading-relaxed text-[var(--larp-text-secondary)]">基于玩家选择实时生成剧情走向，每一次开局都是独特体验</p>
            </div>
            <div class="text-center">
              <div class="mb-3 text-3xl">🎭</div>
              <h4 class="mb-1 font-semibold text-[var(--larp-gold)]">智能 NPC</h4>
              <p class="text-xs leading-relaxed text-[var(--larp-text-secondary)]">AI 驱动的 NPC 角色，支持记忆上下文与情感反馈</p>
            </div>
            <div class="text-center">
              <div class="mb-3 text-3xl">🔍</div>
              <h4 class="mb-1 font-semibold text-[var(--larp-gold)]">一致性校验</h4>
              <p class="text-xs leading-relaxed text-[var(--larp-text-secondary)]">多轮对话后自动检测剧情矛盾，保障叙事逻辑自洽</p>
            </div>
            <div class="text-center">
              <div class="mb-3 text-3xl">⚡</div>
              <h4 class="mb-1 font-semibold text-[var(--larp-gold)]">智能匹配</h4>
              <p class="text-xs leading-relaxed text-[var(--larp-text-secondary)]">基于经验等级与偏好快速匹配队友，无需漫长等待</p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Bottom divider -->
    <div class="pointer-events-none absolute bottom-0 z-10 flex h-32 w-full items-end justify-center">
      <div class="h-px w-full bg-gradient-to-r from-transparent via-[#2a2015] to-transparent" />
    </div>
  </div>
</template>
