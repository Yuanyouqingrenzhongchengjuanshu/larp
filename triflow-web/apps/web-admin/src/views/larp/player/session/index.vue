<script setup lang="ts">
import type {
  RoomOpeningVO,
  SessionActionDTO,
  SessionActionResult,
  SessionContextVO,
  SessionTimelineItem,
} from '#/api/larp/player';

import { computed, onMounted, onUnmounted, reactive, ref, nextTick, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { getRoomOpening, getSessionContext, getSessionTimeline, submitSessionAction } from '#/api/larp/player';
import { useLarpStore } from '#/store/larp';
import SessionImmersiveScene from './components/session-immersive-scene.vue';

interface LoadSessionOptions {
  forceScrollToBottom?: boolean;
  showLoading?: boolean;
}

const route = useRoute();
const router = useRouter();
const larpStore = useLarpStore();

const loading = ref(false);
const submitting = ref(false);
const errorMessage = ref('');
const context = ref<SessionContextVO | null>(null);
const timeline = ref<SessionTimelineItem[]>([]);
const lastResult = ref<SessionActionResult | null>(null);
const messagesContainer = ref<HTMLElement | null>(null);
const sessionRefreshing = ref(false);
const shouldStickToBottom = ref(true);
let sessionRefreshTimer: ReturnType<typeof setInterval> | null = null;
const TIMELINE_PAGE_SIZE = 10;
const loadedTimelinePage = ref(1);
const olderTimelineExhausted = ref(false);
const loadingOlderTimeline = ref(false);
const openingGuide = ref<RoomOpeningVO | null>(null);
const openingGuideRoomId = ref('');
const guideExpanded = ref(false);
const guideLoading = ref(false);
const endDialogVisible = ref(false);
const settlementRedirecting = ref(false);
const ENDED_SESSION_STATUSES = new Set(['FINISHED', 'SETTLED', 'SETTLING']);

// TTS state
const ttsSupported = computed(() => typeof window !== 'undefined' && typeof window.speechSynthesis !== 'undefined');
const ttsEnabled = ref(false);
const ttsRate = ref(1.0);
const ttsVoice = ref<SpeechSynthesisVoice | null>(null);
const availableVoices = ref<SpeechSynthesisVoice[]>([]);
const speaking = ref(false);
const AUTO_READ_STORAGE_KEY = 'larp-player-auto-read';
const autoReadIncoming = ref(readStoredBoolean(AUTO_READ_STORAGE_KEY, false));

// Action form
const actionForm = reactive<SessionActionDTO>({
  actorId: 2001,
  actionType: 'SPEAK',
  content: '',
});

const sessionId = computed(() => String(route.params.sessionId ?? ''));
const allowedActionOptions = computed(() => context.value?.allowedActions ?? []);

const currentRole = computed(() => context.value?.selfRole ?? {
  roleId: '',
  roleName: '未知角色',
  goals: [],
  privateSetting: '',
  publicSetting: '',
  speakingStyle: '',
  taboos: [],
});
const openingNarrative = computed(() => openingGuide.value?.openingNarrative?.trim() ?? '');
const activeNpcSummaries = computed(() => openingGuide.value?.npcSummaries ?? []);
const immersiveSceneClues = computed(() => context.value?.visibleClues ?? openingGuide.value?.visibleClues ?? []);
const stageGuidance = computed(() => context.value?.stageGuidance ?? openingGuide.value?.stageGuidance ?? null);
const ACTION_LABELS: Record<string, string> = {
  SPEAK: '说话',
  INSPECT: '调查',
  USE_CLUE: '使用线索',
};
const playerGuide = computed(() => {
  const stageName = context.value?.currentStageName || '当前阶段';
  const roleGoals = currentRole.value.goals ?? [];
  const cluesCount = context.value?.visibleClues?.length ?? 0;

  return [
    `你现在处于“${stageName}”，优先围绕当前阶段目标收集口供、核对线索并推动剧情。`,
    roleGoals.length > 0
      ? `你的角色目标：${roleGoals.join('；')}。`
      : '你的角色目标尚未明示，先通过交流与调查明确立场和风险点。',
    cluesCount > 0
      ? `当前已掌握 ${cluesCount} 条线索，适合结合发言与调查交叉验证。`
      : '当前尚无线索露出，建议先发言试探并向关键 NPC 发起调查。',
  ];
});
const actionGuides = computed(() => {
  const actionGuideMap: Record<string, { label: string; description: string }> = {
    SPEAK: {
      label: '说话',
      description: '用于玩家之间公开交流、试探身份或陈述观点，通常不会直接触发新线索。',
    },
    INSPECT: {
      label: '调查',
      description: '用于向 NPC 或场景发起追问，适合索取口供、核对细节和推动阶段进展。',
    },
    USE_CLUE: {
      label: '使用线索',
      description: '用于引用已获取线索进行质证、比对或触发后续剧情，适合临门一脚推进结论。',
    },
  };

  return allowedActionOptions.value.map((action) => {
    const guide = actionGuideMap[action] ?? { label: action, description: '该动作的说明待补充。' };
    return {
      action,
      ...guide,
    };
  });
});

const SCENE_ACTION_TYPE_LABELS: Record<string, string> = {
  GUIDE_PLAYER: '推进建议',
  ANSWER_INVESTIGATION: '调查反馈',
  REACT_TO_CLUE: '线索反馈',
  HOLD_SCENE: '暂缓推进',
  ADVANCE_PLOT: '推动剧情',
  HOLD_STAGE: '维持场景',
};

const SCENE_ACTION_REASON_LABELS: Record<string, string> = {
  NON_SPOILER_HINT: '非剧透提示',
  FACT_GUIDANCE: '事实导向',
  PLAYER_PRESENTED_CLUE: '已响应线索',
  WAIT_FOR_MORE_EVIDENCE: '需更多证据',
};

const MEMORY_TYPE_LABELS: Record<string, string> = {
  PROGRESS_HINT: '进展提示',
  INVESTIGATION_NOTE: '调查记录',
  CLUE_VERIFICATION: '线索核验',
  ROLE_MEMORY: '角色记忆',
  CLUE_MEMORY: '线索记录',
  PLOT_SUMMARY: '剧情摘要',
};

const RISK_LEVEL_LABELS: Record<string, string> = {
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高',
  STATE_CONFLICT: '冲突',
};

const INTERNAL_RISK_CODES = new Set(['NONE', 'LOW', 'MEDIUM', 'HIGH', 'STATE_CONFLICT']);

const lastSceneFeedback = computed(() => {
  const sceneAction = lastResult.value?.sceneAction;
  if (!sceneAction?.actionType) {
    return null;
  }
  const actionType = sceneAction.actionType.trim().toUpperCase();
  const actionLabel = sceneAction.actionLabel?.trim().toUpperCase() ?? '';
  return {
    typeLabel: SCENE_ACTION_TYPE_LABELS[actionType] ?? actionType,
    actionLabel: SCENE_ACTION_REASON_LABELS[actionLabel] ?? sceneAction.actionLabel ?? '',
  };
});

const readableMemoryWrites = computed(() => {
  return (lastResult.value?.memoryWrites ?? []).map((memoryWrite) => {
    const memoryType = memoryWrite.memoryType?.trim().toUpperCase() ?? '';
    return {
      ...memoryWrite,
      displayType: MEMORY_TYPE_LABELS[memoryType] ?? memoryWrite.memoryType,
    };
  });
});

const readableRiskLevel = computed(() => {
  const riskLevel = lastResult.value?.riskLevel?.trim().toUpperCase() ?? '';
  if (!riskLevel || riskLevel === 'NONE' || riskLevel === 'LOW') {
    return '';
  }
  return RISK_LEVEL_LABELS[riskLevel] ?? riskLevel;
});

const readableRiskNotice = computed(() => {
  const riskNotice = lastResult.value?.riskNotice?.trim() ?? '';
  if (!riskNotice) {
    return '';
  }
  return INTERNAL_RISK_CODES.has(riskNotice.toUpperCase()) ? '' : riskNotice;
});

const recommendedActionLabels = computed(() => {
  return (stageGuidance.value?.suggestedActions ?? []).map((action) => ACTION_LABELS[action] ?? action);
});

const nextActionCue = computed(() => {
  const hint = stageGuidance.value?.nextStepHint?.trim() ?? '';
  return hint;
});

const sessionEnded = computed(() => {
  const sessionStatus = context.value?.sessionStatus?.trim().toUpperCase() ?? '';
  return ENDED_SESSION_STATUSES.has(sessionStatus) || context.value?.currentStageId === 'stage-ending';
});

const sessionStatusLabel = computed(() => sessionEnded.value || endDialogVisible.value ? '已结束' : '进行中');

const sessionStatusBadgeClass = computed(() =>
  sessionEnded.value || endDialogVisible.value
    ? 'bg-[var(--larp-danger-bg)] text-[var(--larp-danger-text)]'
    : 'bg-[var(--larp-success-bg)] text-[var(--larp-success-text)]',
);

// Map timeline items to chat messages
const chatMessages = computed(() => {
  const msgs: Array<{
    id: string;
    speakerType: string;
    speakerName: string;
    avatar: string;
    roleTag: string;
    content: string;
    time: string;
    isPlayer: boolean;
    isSelf: boolean;
    isSystem: boolean;
  }> = [];

  for (const item of timeline.value) {
    if (item.eventType === 'PLAYER_ACTION') {
      const speakerName = item.speakerDisplayName || item.speakerRoleName || '玩家';
      const roleTag = item.speakerRoleName && item.speakerRoleName !== speakerName
        ? item.speakerRoleName
        : '';
      const avatar = item.speakerAvatar || `https://api.dicebear.com/9.x/notionists/svg?seed=${encodeURIComponent(speakerName)}`;
      const isSelf = String(item.speakerRoleId ?? '') !== ''
        ? String(item.speakerRoleId) === String(currentRole.value.roleId ?? '')
        : item.speakerRoleName === currentRole.value.roleName;
      msgs.push({
        id: item.id,
        speakerType: item.speakerType,
        speakerName,
        avatar,
        roleTag,
        content: item.eventSummary,
        time: formatTime(item.createTime),
        isPlayer: item.speakerType === 'PLAYER',
        isSelf,
        isSystem: false,
      });
    } else if (item.eventType === 'NPC_REPLY') {
      const npcName = item.speakerDisplayName || item.speakerRoleName || '神秘人';
      const npcContent = item.eventSummary;
      const roleTag = item.speakerRoleName && item.speakerRoleName !== npcName
        ? item.speakerRoleName
        : '';

      msgs.push({
        id: item.id,
        speakerType: 'NPC',
        speakerName: npcName,
        avatar: item.speakerAvatar || `https://api.dicebear.com/9.x/personas/svg?seed=${encodeURIComponent(npcName)}`,
        roleTag,
        content: npcContent,
        time: formatTime(item.createTime),
        isPlayer: false,
        isSelf: false,
        isSystem: false,
      });
    } else if (item.eventType === 'SYSTEM' || item.eventType === 'STAGE_TRANSITION') {
      msgs.push({
        id: item.id,
        speakerType: 'SYSTEM',
        speakerName: '系统',
        avatar: '',
        roleTag: '',
        content: item.eventSummary,
        time: formatTime(item.createTime),
        isPlayer: false,
        isSelf: false,
        isSystem: true,
      });
    }
  }

  return msgs;
});

const latestHistoryRecord = computed(() => {
  if (chatMessages.value.length === 0) {
    return null;
  }
  return chatMessages.value[chatMessages.value.length - 1] ?? null;
});

function formatTime(iso: string): string {
  try {
    const d = new Date(iso);
    return `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`;
  } catch {
    return iso;
  }
}

function readStoredBoolean(key: string, fallback = false) {
  if (typeof window === 'undefined') {
    return fallback;
  }
  const raw = window.localStorage.getItem(key);
  if (raw === null) {
    return fallback;
  }
  return raw === 'true';
}

function formatSpeechPayload(message: { speakerName: string; content: string }) {
  return `${message.speakerName}说：${message.content}`;
}

function resolveNewTimelineItems(previousItems: SessionTimelineItem[], nextItems: SessionTimelineItem[]) {
  if (!previousItems.length) {
    return [];
  }
  const previousIds = new Set(previousItems.map(item => String(item.id)));
  return nextItems.filter(item => !previousIds.has(String(item.id)));
}

function resolveTimelineSortValue(item: SessionTimelineItem) {
  const time = Date.parse(item.createTime ?? '');
  if (!Number.isNaN(time)) {
    return time;
  }
  const numericId = Number(item.id);
  return Number.isFinite(numericId) ? numericId : 0;
}

function compareTimelineItems(a: SessionTimelineItem, b: SessionTimelineItem) {
  const sortDelta = resolveTimelineSortValue(a) - resolveTimelineSortValue(b);
  if (sortDelta !== 0) {
    return sortDelta;
  }
  return String(a.id).localeCompare(String(b.id), undefined, { numeric: true });
}

function mergeTimelineItems(previousItems: SessionTimelineItem[], nextItems: SessionTimelineItem[]) {
  const mergedItems = new Map<string, SessionTimelineItem>();
  for (const item of previousItems) {
    mergedItems.set(String(item.id), item);
  }
  for (const item of nextItems) {
    mergedItems.set(String(item.id), item);
  }
  return Array.from(mergedItems.values()).sort(compareTimelineItems);
}

async function ensureOpeningGuideLoaded(roomId: string) {
  if (!roomId || openingGuideRoomId.value === roomId || guideLoading.value) {
    return;
  }

  guideLoading.value = true;
  try {
    openingGuide.value = await getRoomOpening(roomId);
    openingGuideRoomId.value = roomId;
  } catch {
    if (openingGuideRoomId.value !== roomId) {
      openingGuide.value = null;
    }
  } finally {
    guideLoading.value = false;
  }
}

// TTS
function initVoices() {
  if (!ttsSupported.value) {
    availableVoices.value = [];
    ttsVoice.value = null;
    return;
  }
  const voices = window.speechSynthesis.getVoices();
  // Prefer Chinese voices
  const chineseVoices = voices.filter(v => v.lang.includes('zh') || v.lang.includes('CN'));
  availableVoices.value = chineseVoices.length > 0 ? chineseVoices : voices;
  if (availableVoices.value.length > 0 && !ttsVoice.value) {
    ttsVoice.value = availableVoices.value[0] ?? null;
  }
}

function speakText(text: string) {
  if (!ttsSupported.value || !ttsEnabled.value || !text) return;
  stopSpeaking();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.rate = ttsRate.value;
  utterance.lang = 'zh-CN';
  if (ttsVoice.value) utterance.voice = ttsVoice.value;
  utterance.onstart = () => { speaking.value = true; };
  utterance.onend = () => { speaking.value = false; };
  utterance.onerror = () => { speaking.value = false; };
  window.speechSynthesis.speak(utterance);
}

function stopSpeaking() {
  if (!ttsSupported.value) {
    speaking.value = false;
    return;
  }
  window.speechSynthesis.cancel();
  speaking.value = false;
}

function speakMessage(content: string) {
  if (!speaking.value) {
    speakText(content);
  } else {
    stopSpeaking();
  }
}

function speakAll() {
  const latest = chatMessages.value.slice(-3);
  const text = latest.map(m => `${m.speakerName}说：${m.content}`).join('。');
  speakText(text);
}

function isNearBottom() {
  if (!messagesContainer.value) return true;
  const el = messagesContainer.value;
  return el.scrollHeight - el.scrollTop - el.clientHeight < 96;
}

function handleMessagesScroll() {
  shouldStickToBottom.value = isNearBottom();
}

async function loadSession(options: LoadSessionOptions = {}) {
  const showLoading = options.showLoading ?? true;
  const keepAtBottom = options.forceScrollToBottom || shouldStickToBottom.value;
  const previousTimeline = [...timeline.value];

  if (showLoading) {
    loading.value = true;
  }
  errorMessage.value = '';
  try {
    const [nextContext, nextTimeline] = await Promise.all([
      getSessionContext(sessionId.value),
      getSessionTimeline(sessionId.value, {
        pageNum: 1,
        pageSize: TIMELINE_PAGE_SIZE,
      }),
    ]);
    const mergedTimeline = mergeTimelineItems(previousTimeline, nextTimeline);
    context.value = nextContext;
    timeline.value = mergedTimeline;
    if (nextTimeline.length < TIMELINE_PAGE_SIZE) {
      olderTimelineExhausted.value = true;
    }
    actionForm.actorId = nextContext.selfRole?.roleId;
    actionForm.expectedStageId = nextContext.currentStageId;
    if (!allowedActionOptions.value.includes(actionForm.actionType)) {
      actionForm.actionType = (allowedActionOptions.value[0] as SessionActionDTO['actionType'] | undefined) ?? 'SPEAK';
    }

    larpStore.updateCurrentContext({
      scriptId: String(nextContext.scriptId),
      roomId: String(nextContext.roomId),
      sessionId: String(nextContext.sessionId),
    });
    larpStore.setPageStatus('playerSession', nextContext.sessionStatus as never);
    await ensureOpeningGuideLoaded(String(nextContext.roomId));
    if (isFinishedSessionStatus(nextContext.sessionStatus) || nextContext.currentStageId === 'stage-ending') {
      showEndDialog();
    }

    const newTimelineItems = resolveNewTimelineItems(previousTimeline, mergedTimeline);
    const incomingMessages = newTimelineItems
      .filter(item => item.eventType === 'NPC_REPLY' || item.eventType === 'PLAYER_ACTION')
      .filter(item => item.speakerType !== 'PLAYER' || String(item.speakerRoleId ?? '') !== String(nextContext.selfRole?.roleId ?? ''));

    await nextTick();
    if (keepAtBottom || newTimelineItems.length > 0) {
      scrollToBottom();
    }
    if (ttsEnabled.value && autoReadIncoming.value && incomingMessages.length > 0 && !submitting.value) {
      const content = incomingMessages
        .map(item => formatSpeechPayload({
          speakerName: item.speakerDisplayName || item.speakerRoleName || '角色',
          content: item.eventSummary,
        }))
        .join('。');
      if (content) {
        window.setTimeout(() => speakText(content), 200);
      }
    }
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '加载会话失败';
    larpStore.setPageStatus('playerSession', 'ERROR');
  } finally {
    if (showLoading) {
      loading.value = false;
    }
  }
}

async function loadOlderTimeline() {
  if (loadingOlderTimeline.value || olderTimelineExhausted.value) {
    return;
  }
  loadingOlderTimeline.value = true;
  const nextPage = loadedTimelinePage.value + 1;
  try {
    const olderTimeline = await getSessionTimeline(sessionId.value, {
      pageNum: nextPage,
      pageSize: TIMELINE_PAGE_SIZE,
    });
    if (olderTimeline.length === 0) {
      olderTimelineExhausted.value = true;
      return;
    }
    timeline.value = mergeTimelineItems(olderTimeline, timeline.value);
    loadedTimelinePage.value = nextPage;
    if (olderTimeline.length < TIMELINE_PAGE_SIZE) {
      olderTimelineExhausted.value = true;
    }
    await nextTick();
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '加载更早记录失败';
  } finally {
    loadingOlderTimeline.value = false;
  }
}

function scrollToBottom() {
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight;
    shouldStickToBottom.value = true;
  }
}

async function refreshSessionSilently() {
  if (sessionRefreshing.value || submitting.value || endDialogVisible.value || sessionEnded.value || document.hidden) {
    return;
  }
  sessionRefreshing.value = true;
  try {
    await loadSession({ showLoading: false });
  } finally {
    sessionRefreshing.value = false;
  }
}

function startSessionRefreshLoop() {
  stopSessionRefreshLoop();
  sessionRefreshTimer = setInterval(() => {
    void refreshSessionSilently();
  }, 1000);
}

function stopSessionRefreshLoop() {
  if (sessionRefreshTimer) {
    clearInterval(sessionRefreshTimer);
    sessionRefreshTimer = null;
  }
}

function handleVisibilityChange() {
  if (!document.hidden && !endDialogVisible.value && !sessionEnded.value) {
    void refreshSessionSilently();
  }
}

async function handleSubmitAction() {
  if (!context.value || !actionForm.content?.trim()) return;
  stopSpeaking();

  submitting.value = true;
  errorMessage.value = '';
  try {
    const result = await submitSessionAction(sessionId.value, {
      ...actionForm,
      content: actionForm.content.trim(),
      expectedStageId: context.value.currentStageId,
      clientActionId: `player-action-${Date.now()}`,
      clientRequestId: `player-request-${Date.now()}`,
    });
    actionForm.content = '';
    await loadSession({ forceScrollToBottom: true, showLoading: false });
    lastResult.value = result;
    if (result.settlementReady) {
      showEndDialog();
    }

    // TTS on reply
    if (ttsEnabled.value && lastResult.value) {
      const replyText = lastResult.value.replyText
        || (lastResult.value.npcReplies ?? []).map(n => `${n.roleName}：${n.replyText}`).join('。');
      if (replyText) {
        setTimeout(() => speakText(replyText), 500);
      }
    }
  } catch (error) {
    const message = error instanceof Error ? error.message : '提交动作失败';
    if (message.includes('当前剧情阶段已更新')) {
      await loadSession({ showLoading: false });
      errorMessage.value = '检测到剧情阶段已更新，已自动刷新当前会话，请基于最新阶段重新提交。';
      return;
    }
    errorMessage.value = message;
    larpStore.setPageStatus('playerSession', 'ERROR');
  } finally {
    submitting.value = false;
  }
}

function goToSettlement() {
  settlementRedirecting.value = true;
  router.push(`/player/sessions/${sessionId.value}/settlement`);
}

function goLobby() {
  router.push('/player/lobby');
}

// Reload voices on change
onMounted(() => {
  larpStore.markVisited('playerSession');
  startSessionRefreshLoop();
  document.addEventListener('visibilitychange', handleVisibilityChange);
  if (ttsSupported.value) {
    initVoices();
    if (window.speechSynthesis.onvoiceschanged !== undefined) {
      window.speechSynthesis.onvoiceschanged = initVoices;
    }
  }
});

watch(sessionId, (nextSessionId, previousSessionId) => {
  if (!nextSessionId || nextSessionId === previousSessionId) {
    return;
  }
  errorMessage.value = '';
  context.value = null;
  timeline.value = [];
  lastResult.value = null;
  loadedTimelinePage.value = 1;
  olderTimelineExhausted.value = false;
  shouldStickToBottom.value = true;
  openingGuide.value = null;
  openingGuideRoomId.value = '';
  endDialogVisible.value = false;
  settlementRedirecting.value = false;
  stopSpeaking();
  void loadSession({ forceScrollToBottom: true });
}, { immediate: true });

watch(autoReadIncoming, (value) => {
  if (typeof window === 'undefined') {
    return;
  }
  window.localStorage.setItem(AUTO_READ_STORAGE_KEY, String(value));
});

onUnmounted(() => {
  stopSessionRefreshLoop();
  document.removeEventListener('visibilitychange', handleVisibilityChange);
  if (ttsSupported.value && window.speechSynthesis.onvoiceschanged !== undefined) {
    window.speechSynthesis.onvoiceschanged = null;
  }
  stopSpeaking();
});

function isFinishedSessionStatus(status?: string) {
  return ENDED_SESSION_STATUSES.has(status?.trim().toUpperCase() ?? '');
}

function showEndDialog() {
  if (endDialogVisible.value) {
    return;
  }
  stopSessionRefreshLoop();
  endDialogVisible.value = true;
  larpStore.setPageStatus('playerSession', 'FINISHED');
}

</script>

<template>
  <div
    data-testid="player-session-layout"
    class="flex h-[var(--vben-content-height)] max-h-[var(--vben-content-height)] min-h-0 flex-col overflow-hidden bg-[var(--larp-page-bg-deep)]"
  >
    <!-- Top Bar -->
    <header class="shrink-0 border-b border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] px-5 py-3">
      <div class="flex flex-wrap items-center justify-between gap-3">
      <div class="flex items-center gap-4">
        <button
          class="flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-2 text-sm text-[var(--larp-text-primary)] transition hover:border-[var(--larp-panel-border-strong)]"
          @click="goLobby"
        >
          <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7"/></svg>
          返回大厅
        </button>
        <div>
          <h1 class="text-lg font-semibold text-[var(--larp-text-primary)]">{{ context?.selfRole?.roleName ?? '加载中...' }}</h1>
          <p class="text-xs text-[var(--larp-text-secondary)]">
            {{ sessionStatusLabel === '已结束' ? '剧本已结束' : '剧本进行中' }} · {{ context?.currentStageName ?? '' }}
          </p>
        </div>
      </div>
        <div class="flex items-center gap-3">
          <!-- TTS Controls -->
        <div
          v-if="ttsSupported"
          class="flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1.5"
        >
          <button
            class="flex items-center gap-1.5 rounded-lg px-2 py-1 text-xs transition"
            :class="ttsEnabled ? 'bg-[var(--larp-gold-strong)] text-white' : 'text-[var(--larp-text-secondary)]'"
            @click="ttsEnabled = !ttsEnabled"
            title="语音朗读"
          >
            <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15.536 8.464a5 5 0 010 7.072m2.828-9.9a9 9 0 010 12.728M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707A1 1 0 0112 5v14a1 1 0 01-1 1h-2a1 1 0 01-1-1v-3a1 1 0 00-.293-.707z"/></svg>
            朗读
          </button>
          <template v-if="ttsEnabled">
            <select
              v-model="ttsRate"
              class="rounded bg-[var(--larp-page-bg)] px-2 py-1 text-xs text-[var(--larp-text-primary)] outline-none"
              title="语速"
            >
              <option value="0.5">0.5x</option>
              <option value="0.75">0.75x</option>
              <option value="1.0">1.0x</option>
              <option value="1.25">1.25x</option>
              <option value="1.5">1.5x</option>
            </select>
            <button
              class="rounded-lg px-2 py-1 text-xs transition"
              :class="autoReadIncoming ? 'bg-[var(--larp-success-bg)] text-[var(--larp-success-text)]' : 'bg-[var(--larp-page-bg)] text-[var(--larp-text-secondary)]'"
              type="button"
              @click="autoReadIncoming = !autoReadIncoming"
            >
              {{ autoReadIncoming ? '自动播报开' : '自动播报关' }}
            </button>
            <button
              v-if="speaking"
              class="rounded-lg bg-[var(--larp-gold-strong)] px-2 py-1 text-xs text-white"
              @click="stopSpeaking"
            >
              停止
            </button>
          </template>
        </div>
        <div class="flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-2">
          <span class="text-xs text-[var(--larp-text-secondary)]">会话</span>
          <span class="text-sm font-medium text-[var(--larp-text-primary)]">{{ context?.sessionId ?? '--' }}</span>
          <span
            class="rounded px-2 py-0.5 text-xs"
            :class="sessionStatusBadgeClass"
          >
            {{ sessionStatusLabel }}
          </span>
        </div>
      </div>
      </div>
    </header>

    <!-- Main Content -->
    <div class="flex min-h-0 flex-1 overflow-hidden">
      <!-- Chat Area -->
      <main class="flex min-h-0 flex-1 flex-col overflow-hidden">
        <!-- Messages -->
        <div
          ref="messagesContainer"
          class="min-h-0 flex-1 space-y-4 overflow-y-auto px-5 py-4"
          @scroll="handleMessagesScroll"
        >
          <!-- Loading -->
          <div v-if="loading && chatMessages.length === 0" class="flex h-full items-center justify-center">
            <div class="text-center">
              <div class="mx-auto h-10 w-10 animate-spin rounded-full border-2 border-[var(--larp-gold-strong)] border-t-transparent"></div>
              <p class="mt-3 text-sm text-[var(--larp-text-secondary)]">正在加载剧本内容...</p>
            </div>
          </div>

          <!-- Empty -->
          <div v-else-if="!loading && chatMessages.length === 0" class="flex h-full items-center justify-center">
            <div class="text-center">
              <p class="text-4xl">📜</p>
              <p class="mt-3 text-sm text-[var(--larp-text-secondary)]">剧情即将开始...</p>
            </div>
          </div>

          <!-- Messages -->
          <template v-else>
            <div v-if="!olderTimelineExhausted" class="flex justify-center">
              <button
                data-testid="load-older-timeline"
                class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-1.5 text-xs text-[var(--larp-text-secondary)] transition hover:border-[var(--larp-panel-border-strong)] hover:text-[var(--larp-text-primary)] disabled:cursor-not-allowed disabled:opacity-60"
                type="button"
                :disabled="loadingOlderTimeline"
                @click="loadOlderTimeline"
              >
                {{ loadingOlderTimeline ? '加载中...' : '加载更早记录' }}
              </button>
            </div>
            <div
              v-for="msg in chatMessages"
              :key="msg.id"
            >
              <!-- System Message -->
              <div v-if="msg.isSystem" class="flex justify-center">
                <div class="max-w-[70%] rounded-2xl bg-[var(--larp-panel-bg)] px-5 py-2 text-center text-sm text-[var(--larp-text-secondary)]">
                  {{ msg.content }}
                </div>
              </div>

              <!-- Self Message (right) -->
              <div v-else-if="msg.isPlayer && msg.isSelf" class="flex justify-end">
                <div class="max-w-[70%]">
                  <div class="mb-1 flex items-center justify-end gap-2">
                    <span class="text-xs text-[var(--larp-text-secondary)]">{{ msg.speakerName }}</span>
                    <span
                      v-if="msg.roleTag"
                      class="rounded bg-[var(--larp-gold-soft)] px-2 py-0.5 text-xs text-[var(--larp-gold)]"
                    >
                      {{ msg.roleTag }}
                    </span>
                    <span class="text-xs text-[var(--larp-text-secondary)]">{{ msg.time }}</span>
                  </div>
                  <div class="flex items-end justify-end gap-2">
                    <div class="rounded-2xl rounded-br-md bg-[var(--larp-gold-strong)] px-4 py-3">
                      <p class="text-sm leading-relaxed text-white">{{ msg.content }}</p>
                    </div>
                    <img
                      v-if="msg.avatar"
                      :src="msg.avatar"
                      :alt="msg.speakerName"
                      class="h-9 w-9 rounded-full border border-[var(--larp-panel-border)] object-cover"
                    />
                  </div>
                </div>
              </div>

              <!-- NPC / Other Message (left) -->
              <div v-else class="flex justify-start">
                <div class="max-w-[70%]">
                  <div class="mb-1 flex items-center gap-2">
                    <img
                      v-if="msg.avatar"
                      :src="msg.avatar"
                      :alt="msg.speakerName"
                      class="h-9 w-9 rounded-full border border-[var(--larp-panel-border)] object-cover"
                    />
                    <span class="rounded bg-[var(--larp-gold-soft)] px-2 py-0.5 text-xs text-[var(--larp-gold)]">{{ msg.speakerName }}</span>
                    <span
                      v-if="msg.roleTag"
                      class="rounded bg-[var(--larp-page-bg)] px-2 py-0.5 text-xs text-[var(--larp-text-secondary)]"
                    >
                      {{ msg.roleTag }}
                    </span>
                    <span class="text-xs text-[var(--larp-text-muted)]">{{ msg.time }}</span>
                    <button
                      v-if="ttsSupported && ttsEnabled"
                      class="rounded p-1 text-xs text-[var(--larp-text-muted)] transition hover:bg-[var(--larp-gold-soft)] hover:text-[var(--larp-text-primary)]"
                      :title="speaking ? '停止朗读' : '朗读'"
                      @click="speakMessage(msg.content)"
                    >
                      <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15.536 8.464a5 5 0 010 7.072m2.828-9.9a9 9 0 010 12.728M5.586 15H4a1 1 0 01-1-1v-4a1 1 0 011-1h1.586l4.707-4.707A1 1 0 0112 5v14a1 1 0 01-1 1h-2a1 1 0 01-1-1v-3a1 1 0 00-.293-.707z"/></svg>
                    </button>
                  </div>
                  <div class="flex items-end gap-2">
                    <div class="rounded-2xl rounded-bl-md bg-[var(--larp-panel-bg)] px-4 py-3">
                      <p class="text-sm leading-relaxed text-[var(--larp-text-primary)]">{{ msg.content }}</p>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </template>
        </div>

        <!-- Input Area -->
        <div
          data-testid="session-composer"
          class="shrink-0 border-t border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg-strong)] p-3"
        >
          <!-- Action Type Tabs -->
          <div class="mb-3 flex items-center gap-2">
            <span class="text-xs text-[var(--larp-text-secondary)]">动作类型：</span>
            <div class="flex gap-2">
              <button
                v-for="action in allowedActionOptions"
                :key="action"
                class="rounded-lg px-3 py-1 text-xs font-medium transition"
                :class="actionForm.actionType === action
                  ? 'bg-[var(--larp-gold-strong)] text-white'
                  : 'bg-[var(--larp-panel-bg)] text-[var(--larp-text-secondary)] hover:bg-[var(--larp-gold-soft)]'"
                @click="actionForm.actionType = action as SessionActionDTO['actionType']"
              >
                {{ action === 'SPEAK' ? '💬 说话' : action === 'INSPECT' ? '🔍 调查' : '🔑 使用线索' }}
              </button>
            </div>
            <button
              v-if="ttsSupported && ttsEnabled && chatMessages.length > 0"
              class="ml-auto rounded-lg bg-[var(--larp-success-bg)] px-3 py-1 text-xs text-[var(--larp-success-text)] transition hover:brightness-110"
              @click="speakAll"
            >
              🔊 朗读全部
            </button>
          </div>

          <div
            v-if="stageGuidance || recommendedActionLabels.length > 0"
            class="mb-3 flex flex-wrap items-center gap-2 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-2.5"
          >
            <span class="rounded-full bg-[var(--larp-gold-soft)] px-2.5 py-1 text-xs font-medium text-[var(--larp-gold)]">
              {{ context?.currentStageName ?? '当前阶段' }}
            </span>
            <p
              v-if="stageGuidance?.objective"
              class="min-w-0 flex-1 text-xs leading-6 text-[var(--larp-text-secondary)]"
            >
              {{ stageGuidance.objective }}
            </p>
            <p
              v-if="nextActionCue"
              class="text-xs leading-6 text-[var(--larp-text-primary)]"
            >
              下一步：{{ nextActionCue }}
            </p>
            <div v-if="recommendedActionLabels.length" class="flex flex-wrap gap-2">
              <span
                v-for="label in recommendedActionLabels.slice(0, 2)"
                :key="label"
                class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-2.5 py-1 text-xs text-[var(--larp-text-primary)]"
              >
                {{ label }}
              </span>
            </div>
          </div>

          <!-- Error -->
          <div v-if="errorMessage" class="mb-3 rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-2 text-sm text-[var(--larp-danger-text)]">
            {{ errorMessage }}
          </div>

          <div
            v-if="sessionEnded || endDialogVisible"
            data-testid="session-ended-inline"
            class="mb-3 rounded-xl border border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] px-4 py-2 text-sm text-[var(--larp-success-text)]"
          >
            本局已达成终局条件，互动输入已关闭，请点击“进入结算”查看最终结果。
          </div>

          <!-- Input + Submit -->
          <div class="flex gap-3">
            <textarea
              data-testid="session-action-content"
              v-model="actionForm.content"
              class="flex-1 resize-none rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-5 py-3 text-sm text-[var(--larp-text-primary)] outline-none placeholder-[var(--larp-text-muted)] focus:border-[var(--larp-panel-border-strong)]"
              :placeholder="actionForm.actionType === 'SPEAK' ? '输入你要说的话...' : actionForm.actionType === 'INSPECT' ? '描述你要调查的内容...' : '描述你如何使用线索...'"
              rows="2"
              :disabled="submitting || sessionEnded || endDialogVisible"
              @keydown.enter.exact.prevent="handleSubmitAction"
            />
            <button
              data-testid="submit-session-action"
              :disabled="submitting || sessionEnded || endDialogVisible || !actionForm.content?.trim()"
              class="flex h-[72px] w-16 flex-col items-center justify-center gap-1 rounded-2xl bg-[var(--larp-gold-strong)] px-4 text-sm font-medium text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50"
              @click="handleSubmitAction"
            >
              <svg v-if="submitting" class="h-5 w-5 animate-spin" fill="none" viewBox="0 0 24 24"><circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/><path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/></svg>
              <svg v-else class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 19l9 2-9-18-9 18 9-2zm0 0v-8"/></svg>
              <span class="text-xs">{{ submitting ? '发送中' : '发送' }}</span>
            </button>
          </div>
        </div>
      </main>

      <!-- Sidebar -->
      <aside class="hidden w-72 min-h-0 flex-shrink-0 overflow-y-auto border-l border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] p-4 xl:block">
        <SessionImmersiveScene
          :camp="currentRole.camp"
          :clues="immersiveSceneClues"
          :npcs="activeNpcSummaries"
          :objective="stageGuidance?.objective"
          :role-name="currentRole.roleName"
          :stage-id="context?.currentStageId"
          :stage-name="context?.currentStageName"
        />

        <section class="mb-4 overflow-hidden rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)]">
          <button
            data-testid="session-guide-toggle"
            class="flex w-full items-center justify-between px-4 py-3 text-left transition hover:bg-[var(--larp-gold-soft)]"
            type="button"
            @click="guideExpanded = !guideExpanded"
          >
            <div>
              <p class="text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">玩家指引</p>
              <p class="mt-1 text-sm text-[var(--larp-text-primary)]">当前阶段怎么玩、该找谁、该用什么动作</p>
            </div>
            <span
              class="text-xs text-[var(--larp-text-muted)] transition-transform duration-200"
              :class="guideExpanded ? 'rotate-180' : ''"
            >
              ▼
            </span>
          </button>
          <div
            v-if="guideExpanded"
            data-testid="session-guide-panel"
            class="space-y-4 border-t border-[var(--larp-panel-border)] px-4 py-4 transition-all duration-200"
          >
            <div
              v-if="stageGuidance"
              class="space-y-3 rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold-soft)] px-3 py-3"
            >
              <div>
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">阶段目标</p>
                <p class="mt-1 text-sm leading-6 text-[var(--larp-text-primary)]">{{ stageGuidance.objective }}</p>
              </div>
              <div v-if="stageGuidance.nextStepHint">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">下一步建议</p>
                <p class="mt-1 text-sm leading-6 text-[var(--larp-text-primary)]">{{ stageGuidance.nextStepHint }}</p>
              </div>
              <div v-if="recommendedActionLabels.length">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">推荐动作</p>
                <div class="mt-2 flex flex-wrap gap-2">
                  <span
                    v-for="label in recommendedActionLabels"
                    :key="label"
                    class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-text-primary)]"
                  >
                    {{ label }}
                  </span>
                </div>
              </div>
              <div v-if="stageGuidance.suggestedTargets?.length">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">推荐对象</p>
                <div class="mt-2 flex flex-wrap gap-2">
                  <span
                    v-for="target in stageGuidance.suggestedTargets"
                    :key="target"
                    class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-text-primary)]"
                  >
                    {{ target }}
                  </span>
                </div>
              </div>
              <div v-if="stageGuidance.suggestedClues?.length">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">推荐线索</p>
                <div class="mt-2 flex flex-wrap gap-2">
                  <span
                    v-for="clue in stageGuidance.suggestedClues"
                    :key="clue"
                    class="rounded-full border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-1 text-xs text-[var(--larp-text-primary)]"
                  >
                    {{ clue }}
                  </span>
                </div>
              </div>
            </div>

            <div class="space-y-2">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">阶段建议</p>
              <p
                v-for="tip in playerGuide"
                :key="tip"
                class="text-sm leading-6 text-[var(--larp-text-primary)]"
              >
                {{ tip }}
              </p>
            </div>

            <div v-if="openingNarrative" class="space-y-2">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">背景提要</p>
              <p class="text-sm leading-6 text-[var(--larp-text-secondary)]">{{ openingNarrative }}</p>
            </div>

            <div class="space-y-2">
              <div class="flex items-center justify-between">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">可交互 NPC</p>
                <span v-if="guideLoading" class="text-xs text-[var(--larp-text-muted)]">加载中...</span>
              </div>
              <div v-if="activeNpcSummaries.length" class="space-y-2">
                <article
                  v-for="npc in activeNpcSummaries"
                  :key="npc.npcRoleId"
                  class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-3"
                >
                  <p class="text-sm font-medium text-[var(--larp-text-primary)]">{{ npc.roleName }}</p>
                  <p class="mt-1 text-xs leading-5 text-[var(--larp-text-secondary)]">{{ npc.shortIntro }}</p>
                </article>
              </div>
              <p v-else class="text-xs text-[var(--larp-text-muted)]">当前暂无 NPC 说明。</p>
            </div>

            <div class="space-y-2">
              <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">动作说明</p>
              <article
                v-for="guide in actionGuides"
                :key="guide.action"
                class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-page-bg)] px-3 py-3"
              >
                <div class="flex items-center justify-between gap-2">
                  <p class="text-sm font-medium text-[var(--larp-text-primary)]">{{ guide.label }}</p>
                  <span
                    class="rounded-full px-2 py-0.5 text-xs"
                    :class="actionForm.actionType === guide.action
                      ? 'bg-[var(--larp-gold-soft)] text-[var(--larp-gold)]'
                      : 'bg-[var(--larp-panel-bg)] text-[var(--larp-text-muted)]'"
                  >
                    {{ guide.action }}
                  </span>
                </div>
                <p class="mt-1 text-xs leading-5 text-[var(--larp-text-secondary)]">{{ guide.description }}</p>
              </article>
            </div>
          </div>
        </section>

        <section class="mb-4 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4">
          <h3 class="text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">我的角色</h3>
          <p class="mt-2 text-lg font-semibold text-[var(--larp-text-primary)]">{{ currentRole.roleName }}</p>
          <p v-if="currentRole.publicSetting" class="mt-2 text-sm leading-6 text-[var(--larp-text-secondary)]">
            {{ currentRole.publicSetting }}
          </p>
          <div v-if="currentRole.privateSetting" class="mt-3 rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold-soft)] px-3 py-3">
            <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">私密信息</p>
            <p class="mt-2 text-sm leading-6 text-[var(--larp-text-primary)]">{{ currentRole.privateSetting }}</p>
          </div>
          <p v-if="currentRole.speakingStyle" class="mt-3 text-xs text-[var(--larp-text-muted)]">
            发言风格：{{ currentRole.speakingStyle }}
          </p>
          <p v-if="currentRole.camp" class="mt-2 text-xs text-[var(--larp-text-muted)]">
            所属阵营：{{ currentRole.camp }}
          </p>
          <div v-if="currentRole.goals?.length" class="mt-3">
            <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">当前目标</p>
            <ul class="mt-2 space-y-1">
              <li v-for="goal in currentRole.goals" :key="goal" class="text-sm leading-6 text-[var(--larp-text-primary)]">- {{ goal }}</li>
            </ul>
          </div>
          <div v-if="currentRole.taboos?.length" class="mt-3">
            <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">禁忌提醒</p>
            <ul class="mt-2 space-y-1">
              <li v-for="taboo in currentRole.taboos" :key="taboo" class="text-sm leading-6 text-[var(--larp-text-secondary)]">- {{ taboo }}</li>
            </ul>
          </div>
        </section>

        <!-- Stage Info -->
        <section class="mb-4 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] p-4">
          <h3 class="text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">当前阶段</h3>
          <p class="mt-2 text-lg font-semibold text-[var(--larp-text-primary)]">{{ context?.currentStageName ?? '--' }}</p>
          <p class="mt-1 text-xs text-[var(--larp-text-muted)]">{{ context?.currentStageId ?? '' }}</p>
        </section>

        <!-- Visible Clues -->
        <section class="mb-4">
          <h3 class="mb-3 flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">
            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2"/></svg>
            已知线索
          </h3>
          <div class="space-y-2">
            <div
              v-for="clue in context?.visibleClues ?? []"
              :key="clue.clueId"
              class="flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-2"
            >
              <span class="h-2 w-2 rounded-full bg-[var(--larp-gold)]"></span>
              <span class="flex-1 text-sm text-[var(--larp-text-primary)]">{{ clue.title }}</span>
              <span class="rounded bg-[var(--larp-page-bg)] px-2 py-0.5 text-xs text-[var(--larp-text-secondary)]">{{ clue.status }}</span>
            </div>
            <p v-if="!context?.visibleClues?.length" class="text-xs text-[var(--larp-text-muted)]">暂无已知线索</p>
          </div>
        </section>

        <!-- Recent Events -->
        <section class="mb-4">
          <h3 class="mb-3 flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">
            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>
            关键进展
          </h3>
          <div class="space-y-2">
            <div
              v-for="event in context?.recentEvents ?? []"
              :key="event.eventId"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-2"
            >
              <p class="text-sm text-[var(--larp-text-primary)]">{{ event.summary }}</p>
              <p class="mt-1 text-xs text-[var(--larp-text-muted)]">{{ event.occurredAt }}</p>
            </div>
            <p v-if="!context?.recentEvents?.length" class="text-xs text-[var(--larp-text-muted)]">暂无关键进展</p>
          </div>
        </section>

        <!-- Action Result Feedback -->
        <section v-if="lastResult" class="mb-4">
          <h3 class="mb-3 flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-[var(--larp-text-secondary)]">
            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z"/></svg>
            剧情反馈
          </h3>
          <div class="space-y-3">
            <div
              v-if="lastSceneFeedback"
              class="rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-gold-soft)] px-4 py-3"
            >
              <div class="flex items-center justify-between gap-3">
                <p class="text-xs uppercase tracking-wider text-[var(--larp-text-secondary)]">行动判定</p>
                <span class="rounded-full bg-[var(--larp-panel-bg)] px-2 py-0.5 text-xs text-[var(--larp-text-primary)]">
                  {{ lastSceneFeedback.typeLabel }}
                </span>
              </div>
              <p v-if="lastSceneFeedback.actionLabel" class="mt-2 text-sm text-[var(--larp-text-primary)]">
                {{ lastSceneFeedback.actionLabel }}
              </p>
              <p v-if="nextActionCue" class="mt-2 text-sm text-[var(--larp-text-secondary)]">
                建议立即执行：{{ nextActionCue }}
              </p>
            </div>
            <div
              v-if="lastResult.replyText"
              class="rounded-xl border border-[var(--larp-success-border)] bg-[var(--larp-success-bg)] px-4 py-3"
            >
              <p class="text-sm leading-relaxed text-[var(--larp-success-text)]">{{ lastResult.replyText }}</p>
            </div>
            <div
              v-for="clue in lastResult.clueUpdates ?? []"
              :key="clue.clueId"
              class="flex items-center gap-2 rounded-xl border border-[var(--larp-panel-border-strong)] bg-[var(--larp-panel-bg)] px-3 py-2"
            >
              <span class="text-lg">🔍</span>
              <div>
                <p class="text-sm text-[var(--larp-text-primary)]">{{ clue.title }}</p>
                <p class="text-xs text-[var(--larp-text-secondary)]">{{ clue.status }}</p>
              </div>
            </div>
            <div
              v-for="mw in readableMemoryWrites"
              :key="`${mw.memoryType}-${mw.summary}`"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-3 py-2"
            >
              <p class="text-xs text-[var(--larp-text-secondary)]">{{ mw.displayType }}</p>
              <p class="text-sm text-[var(--larp-text-primary)]">{{ mw.summary }}</p>
            </div>
            <p
              v-if="readableRiskLevel"
              class="rounded-xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 text-sm text-[var(--larp-text-primary)]"
            >
              风险等级：{{ readableRiskLevel }}
            </p>
            <p
              v-if="readableRiskNotice"
              class="rounded-xl border border-[var(--larp-danger-border)] bg-[var(--larp-danger-bg)] px-4 py-3 text-sm text-[var(--larp-danger-text)]"
            >
              风险提示：{{ readableRiskNotice }}
            </p>
          </div>
        </section>

        <!-- Settlement Button -->
        <button
          class="w-full rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3 text-sm text-[var(--larp-text-secondary)] transition hover:bg-[var(--larp-gold-soft)]"
          @click="goToSettlement"
        >
          查看结算页
        </button>
      </aside>
    </div>

    <div
      v-if="endDialogVisible"
      data-testid="session-ended-dialog"
      class="fixed inset-0 z-50 flex items-center justify-center bg-black/55 px-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="session-ended-title"
    >
      <section class="w-full max-w-xl rounded-[28px] border border-[var(--larp-panel-border-strong)] bg-[var(--larp-panel-bg-strong)] p-6 shadow-2xl">
        <p class="text-xs uppercase tracking-[0.32em] text-[var(--larp-text-muted)]">Session Complete</p>
        <h2 id="session-ended-title" class="mt-2 text-2xl font-semibold text-[var(--larp-text-primary)]">剧本已结束</h2>
        <p class="mt-3 text-sm leading-6 text-[var(--larp-text-secondary)]">
          当前剧情已达到终局条件，本局互动已锁定，接下来进入结算页查看阵营结果、角色结果和复盘摘要。
        </p>

        <div
          v-if="latestHistoryRecord"
          class="mt-5 rounded-2xl border border-[var(--larp-panel-border)] bg-[var(--larp-panel-bg)] px-4 py-3"
        >
          <p class="text-xs uppercase tracking-[0.24em] text-[var(--larp-text-muted)]">最后一条历史记录</p>
          <p class="mt-2 text-sm leading-6 text-[var(--larp-text-primary)]">
            {{ latestHistoryRecord.speakerName }}：{{ latestHistoryRecord.content }}
          </p>
          <p class="mt-1 text-xs text-[var(--larp-text-muted)]">{{ latestHistoryRecord.time }}</p>
        </div>

        <div class="mt-6 flex flex-wrap items-center justify-between gap-3">
          <p class="text-xs text-[var(--larp-text-muted)]">
            {{ settlementRedirecting ? '正在进入结算...' : '确认后进入结算页。' }}
          </p>
          <button
            data-testid="session-ended-settlement"
            class="rounded-2xl bg-[var(--larp-gold-strong)] px-5 py-3 text-sm font-medium text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-70"
            type="button"
            :disabled="settlementRedirecting"
            @click="goToSettlement"
          >
            {{ settlementRedirecting ? '进入中...' : '进入结算' }}
          </button>
        </div>
      </section>
    </div>
  </div>
</template>
