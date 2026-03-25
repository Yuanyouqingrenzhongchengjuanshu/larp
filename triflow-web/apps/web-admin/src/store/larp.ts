import type {
  AdminReviewQueueQuery,
  CreatorScriptPageQuery,
  LarpPageStatus,
  PlayerScriptPageQuery,
} from '#/api/larp';

import { computed, reactive, ref } from 'vue';

import { defineStore } from 'pinia';

export type LarpPageKey =
  | 'larpHome'
  | 'playerLobby'
  | 'playerScriptDetail'
  | 'playerMatching'
  | 'playerOpening'
  | 'playerSession'
  | 'playerSettlement'
  | 'creatorScripts'
  | 'creatorScriptCreate'
  | 'creatorScriptDetail'
  | 'creatorVersionOverview'
  | 'creatorVersionRoles'
  | 'creatorVersionPlot'
  | 'creatorVersionClues'
  | 'creatorVersionAiAssist'
  | 'creatorVersionRelease'
  | 'adminReviewQueue'
  | 'adminScriptReview'
  | 'adminRiskEvents'
  | 'adminSessionDetail';

type LarpPageStatusMap = Record<LarpPageKey, LarpPageStatus>;

const defaultPageStatusMap: LarpPageStatusMap = {
  larpHome: 'READY',
  playerLobby: 'READY',
  playerScriptDetail: 'READY',
  playerMatching: 'PENDING_MATCH',
  playerOpening: 'PREPARE',
  playerSession: 'PLAYING',
  playerSettlement: 'FINISHED',
  creatorScripts: 'READY',
  creatorScriptCreate: 'INIT',
  creatorScriptDetail: 'READY',
  creatorVersionOverview: 'READY',
  creatorVersionRoles: 'EDITING',
  creatorVersionPlot: 'EDITING',
  creatorVersionClues: 'EDITING',
  creatorVersionAiAssist: 'GENERATING',
  creatorVersionRelease: 'PENDING_REVIEW',
  adminReviewQueue: 'READY',
  adminScriptReview: 'SUBMITTING',
  adminRiskEvents: 'READY',
  adminSessionDetail: 'READY',
};

export const useLarpStore = defineStore('larp', () => {
  const pageStatusMap = reactive<LarpPageStatusMap>({ ...defaultPageStatusMap });
  const visitedPageKeys = ref<LarpPageKey[]>([]);

  const playerLobbyFilters = reactive<PlayerScriptPageQuery>({
    pageNo: 1,
    pageSize: 10,
  });
  const creatorScriptFilters = reactive<CreatorScriptPageQuery>({
    pageNo: 1,
    pageSize: 10,
  });
  const adminReviewFilters = reactive<AdminReviewQueueQuery>({
    pageNo: 1,
    pageSize: 10,
  });

  const sampleRouteParams = reactive({
    scriptId: 'script_demo_001',
    ticketId: 'ticket_demo_001',
    roomId: 'room_demo_001',
    sessionId: 'session_demo_001',
    versionId: 'version_demo_001',
  });

  const currentContext = reactive({
    scriptId: '',
    ticketId: '',
    roomId: '',
    sessionId: '',
    versionId: '',
  });

  function setPageStatus(pageKey: LarpPageKey, status: LarpPageStatus) {
    pageStatusMap[pageKey] = status;
  }

  function markVisited(pageKey: LarpPageKey) {
    if (!visitedPageKeys.value.includes(pageKey)) {
      visitedPageKeys.value = [...visitedPageKeys.value, pageKey];
    }
  }

  function updateCurrentContext(
    payload: Partial<typeof currentContext>,
  ) {
    Object.assign(currentContext, payload);
  }

  function resetCurrentContext() {
    currentContext.scriptId = '';
    currentContext.ticketId = '';
    currentContext.roomId = '';
    currentContext.sessionId = '';
    currentContext.versionId = '';
  }

  const currentPlayablePath = computed(() =>
    currentContext.sessionId
      ? `/player/sessions/${currentContext.sessionId}`
      : `/player/lobby`,
  );

  return {
    adminReviewFilters,
    creatorScriptFilters,
    currentContext,
    currentPlayablePath,
    markVisited,
    pageStatusMap,
    playerLobbyFilters,
    resetCurrentContext,
    sampleRouteParams,
    setPageStatus,
    updateCurrentContext,
    visitedPageKeys,
  };
});
