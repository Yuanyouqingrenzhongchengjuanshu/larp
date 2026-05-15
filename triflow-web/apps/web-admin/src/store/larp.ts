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
  creatorVersionAiAssist: 'INIT',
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
    pageNum: 1,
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

  const creatorScriptDraft = reactive({
    title: '',
    theme: '',
    worldType: '',
    summary: '',
    playerCountMin: 4,
    playerCountMax: 6,
    expectedDurationMinutes: 120,
  });

  const creatorAiDraft = reactive({
    taskId: '',
    assistType: 'REWRITE_SETTING',
    instruction: '',
    suggestions: [] as string[],
    riskNotes: [] as string[],
  });

  const creatorPlotDraft = reactive({
    versionId: '',
    nodes: [] as Array<{
      nodeId: string;
      nodeType: string;
      stageOrder: number;
      summary: string;
    }>,
    branches: [] as Array<{
      branchId: string;
      fromNodeId: string;
      toNodeId: string;
      triggerRule: string;
    }>,
    lastSavedMessage: '',
  });

  const creatorPlotAssistPreferences = reactive({
    operationMode: 'append',
  });
  const creatorAiModelPreference = reactive({
    modelConfigId: '',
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

  function setCreatorScriptDraft(
    payload: Partial<typeof creatorScriptDraft>,
  ) {
    Object.assign(creatorScriptDraft, payload);
  }

  function setCreatorIdentifiers(payload: { scriptId?: string; versionId?: string }) {
    if (payload.scriptId !== undefined) {
      currentContext.scriptId = payload.scriptId;
    }
    if (payload.versionId !== undefined) {
      currentContext.versionId = payload.versionId;
      creatorPlotDraft.versionId = payload.versionId;
    }
  }

  function setCreatorAiDraft(
    payload: Partial<typeof creatorAiDraft>,
  ) {
    Object.assign(creatorAiDraft, payload);
  }

  function applyAiDraftToPlot(versionId: string) {
    const nodeTypes = ['OPENING', 'INVESTIGATION', 'CONFRONTATION', 'ENDING'];
    const nextNodes = creatorAiDraft.suggestions.map((summary, index) => ({
      nodeId: `node-${index + 1}`,
      nodeType: nodeTypes[index] ?? 'BRANCH',
      stageOrder: index + 1,
      summary,
    }));
    const nextBranches = nextNodes.slice(1).map((node, index) => {
      const previousNode = nextNodes[index];
      return {
        branchId: `branch-${index + 1}`,
        fromNodeId: previousNode ? previousNode.nodeId : '',
        toNodeId: node.nodeId,
        triggerRule: `完成第 ${index + 1} 幕关键对峙后推进`,
      };
    });

    creatorPlotDraft.versionId = versionId;
    creatorPlotDraft.nodes = nextNodes;
    creatorPlotDraft.branches = nextBranches;
    creatorPlotDraft.lastSavedMessage = '';
  }

  function setCreatorPlotDraft(
    payload: Partial<typeof creatorPlotDraft>,
  ) {
    Object.assign(creatorPlotDraft, payload);
  }

  function markCreatorPlotSaved(message = '已保存') {
    creatorPlotDraft.lastSavedMessage = message;
  }

  function setCreatorPlotAssistPreferences(
    payload: Partial<typeof creatorPlotAssistPreferences>,
  ) {
    Object.assign(creatorPlotAssistPreferences, payload);
  }

  function setCreatorAiModelPreference(
    payload: Partial<typeof creatorAiModelPreference>,
  ) {
    Object.assign(creatorAiModelPreference, payload);
  }

  function resetCreatorDraftFlow() {
    setCreatorScriptDraft({
      title: '',
      theme: '',
      worldType: '',
      summary: '',
      playerCountMin: 4,
      playerCountMax: 6,
      expectedDurationMinutes: 120,
    });
    setCreatorAiDraft({
      taskId: '',
      assistType: 'REWRITE_SETTING',
      instruction: '',
      suggestions: [],
      riskNotes: [],
    });
    setCreatorPlotDraft({
      versionId: '',
      nodes: [],
      branches: [],
      lastSavedMessage: '',
    });
    setCreatorPlotAssistPreferences({
      operationMode: 'append',
    });
  }

  const currentPlayablePath = computed(() =>
    currentContext.sessionId
      ? `/player/sessions/${currentContext.sessionId}`
      : `/player/lobby`,
  );

  return {
    adminReviewFilters,
    applyAiDraftToPlot,
    creatorAiModelPreference,
    creatorPlotAssistPreferences,
    creatorScriptFilters,
    creatorAiDraft,
    creatorPlotDraft,
    creatorScriptDraft,
    currentContext,
    currentPlayablePath,
    markVisited,
    markCreatorPlotSaved,
    pageStatusMap,
    playerLobbyFilters,
    resetCurrentContext,
    resetCreatorDraftFlow,
    sampleRouteParams,
    setCreatorAiDraft,
    setCreatorIdentifiers,
    setCreatorAiModelPreference,
    setCreatorPlotAssistPreferences,
    setCreatorPlotDraft,
    setCreatorScriptDraft,
    setPageStatus,
    updateCurrentContext,
    visitedPageKeys,
  };
});
