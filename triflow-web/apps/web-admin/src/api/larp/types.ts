export type LarpId = number | string;

export interface LarpPageResult<T> {
  items: T[];
  total: number;
}

export type LarpPageStatus =
  | 'INIT'
  | 'LOADING'
  | 'READY'
  | 'EMPTY'
  | 'ERROR'
  | 'UNAUTHORIZED'
  | 'PENDING_MATCH'
  | 'CANDIDATE_READY'
  | 'MATCHED'
  | 'FAILED'
  | 'CANCELLED'
  | 'PREPARE'
  | 'PLAYING'
  | 'SETTLING'
  | 'FINISHED'
  | 'EDITING'
  | 'SAVING'
  | 'GENERATING'
  | 'PENDING_REVIEW'
  | 'RELEASED'
  | 'SUBMITTING'
  | 'REVIEW_DONE';

export interface PlayerScriptPageQuery {
  keyword?: string;
  theme?: string;
  playerCount?: number;
  durationLevel?: 'SHORT' | 'MEDIUM' | 'LONG';
  pageNo?: number;
  pageSize?: number;
}

export interface PlayerScriptCard {
  scriptId: LarpId;
  title: string;
  theme: string;
  worldType: string;
  playerCountMin: number;
  playerCountMax: number;
  expectedDurationMinutes: number;
  matchAvailability: boolean;
}

export interface PlayerScriptDetail extends PlayerScriptCard {
  summary: string;
  entryStatus: string;
  matchingNotes: string[];
}

export interface MatchTicketCreateDTO {
  scriptId: LarpId;
  experienceLevel?: string;
  preferredRoleIds?: LarpId[];
  allowRelaxation?: boolean;
  timeBudgetMinutes?: number;
  clientRequestId?: string;
  interestTags?: string[];
  gamePreferences?: string[];
  preferredRoleTags?: string[];
  teamMode?: string;
  maxWaitSeconds?: number;
}

export interface MatchTicketVO {
  ticketId: LarpId;
  scriptId: LarpId;
  matchStatus: string;
  waitStage: number;
  waitSeconds?: number;
  estimatedWaitSeconds?: number;
  currentCandidateId?: string;
  candidateRoomId?: LarpId;
  candidateSessionId?: LarpId;
  fallbackSuggestion?: string;
  requiredPlayerCount?: number;
  currentPlayerCount?: number;
  confirmedPlayerCount?: number;
  currentPlayerConfirmed?: boolean;
  lastUpdatedAt?: string;
  cancelledAt?: string;
  suggestions?: string[];
}

export interface RoomOpeningVO {
  roomId: LarpId;
  sessionId: LarpId;
  scriptId: LarpId;
  roomStatus: string;
  assignedRole: {
    roleId: LarpId;
    roleName: string;
    roleType?: string;
    camp?: string;
    publicSetting?: string;
    privateSetting?: string;
    speakingStyle?: string;
    goals?: string[];
    taboos?: string[];
  };
  openingNarrative: string;
  currentStageId: string;
  currentStageName?: string;
  stageGuidance?: {
    objective?: string;
    nextStepHint?: string;
    suggestedActions?: string[];
    suggestedTargets?: string[];
    suggestedClues?: string[];
  };
  visibleClues: Array<{
    clueId: LarpId;
    title: string;
    status: string;
  }>;
  npcSummaries: Array<{
    npcRoleId: LarpId;
    roleName: string;
    shortIntro: string;
  }>;
}

export interface PlayerActiveSessionVO {
  sessionId: LarpId;
  roomId: LarpId;
  scriptId: LarpId;
  sessionStatus?: string;
  currentStageId?: string;
  currentStageName?: string;
  lastActiveAt?: string;
}

export interface SessionContextVO {
  sessionId: string;
  roomId: string;
  scriptId: string;
  sessionVersion: number;
  sessionStatus: string;
  currentStageId: string;
  currentStageName: string;
  stageGuidance?: {
    objective?: string;
    nextStepHint?: string;
    suggestedActions?: string[];
    suggestedTargets?: string[];
    suggestedClues?: string[];
  };
  selfRole: {
    roleId: string;
    roleName: string;
    roleType?: string;
    camp?: string;
    publicSetting?: string;
    privateSetting?: string;
    speakingStyle?: string;
    goals?: string[];
    taboos?: string[];
  };
  visibleClues: Array<{
    clueId: string;
    title: string;
    status: string;
  }>;
  allowedActions: string[];
  recentEvents: Array<{
    eventId: string;
    summary: string;
    occurredAt: string;
  }>;
}

export interface SessionActionDTO {
  actorId?: LarpId;
  actionType: 'SPEAK' | 'INSPECT' | 'USE_CLUE';
  content?: string;
  targetRoleId?: LarpId;
  targetClueId?: LarpId;
  expectedStageId?: string;
  clientActionId?: string;
  clientRequestId?: string;
}

export interface SessionActionResult {
  actionId: string;
  accepted: boolean;
  requestId?: string;
  sessionVersion: number;
  responseMode: string;
  replyText: string;
  nextNodeCode?: string;
  riskLevel?: string;
  riskNotice?: string;
  settlementReady: boolean;
  npcReplies: Array<{
    npcRoleId: LarpId;
    roleName: string;
    replyText: string;
  }>;
  sceneAction?: {
    actionType?: string;
    actionLabel?: string;
  };
  stageTransition?: {
    fromStageId: string;
    toStageId: string;
    toStageName: string;
  };
  clueUpdates: Array<{
    clueId: string;
    title: string;
    status: string;
  }>;
  memoryWrites: Array<{
    memoryType: string;
    summary: string;
  }>;
}

export interface SessionTimelineItem {
  id: string;
  eventType: string;
  speakerType: string;
  speakerUserId?: LarpId;
  speakerRoleId?: LarpId;
  speakerDisplayName?: string;
  speakerRoleName?: string;
  speakerAvatar?: string;
  eventSummary: string;
  createTime: string;
}

export interface SessionSettlementVO {
  sessionId: string;
  roomId: string;
  endingType: string;
  resultSummary: string;
  settledAt: string;
  campResult?: Array<{
    campName: string;
    result: string;
    summary: string;
  }>;
  roleOutcome?: Array<{
    roleId: string;
    roleName: string;
    camp: string;
    result: string;
    summary: string;
  }>;
  playerFeedback?: {
    title: string;
    description?: string;
    dimensions: Array<{
      code: string;
      label: string;
      hint?: string;
    }>;
  };
}

export interface CreatorScriptPageQuery {
  keyword?: string;
  status?: string;
  pageNum?: number;
  pageSize?: number;
}

export interface CreatorScriptCard {
  scriptId: string;
  title: string;
  theme: string;
  worldType: string;
  status: string;
  latestVersionId?: string;
  updatedAt: string;
}

export interface CreatorScriptCreateDTO {
  title: string;
  theme: string;
  worldType: string;
  summary?: string;
  playerCountMin: number;
  playerCountMax: number;
  expectedDurationMinutes: number;
}

export interface CreatorScriptCreateResult {
  scriptId: string;
  initialVersionId: string;
  status: string;
}

export interface CreatorScriptDetail {
  scriptId: string;
  title: string;
  theme: string;
  worldType: string;
  status: string;
  summary?: string;
  playerCountMin?: number;
  playerCountMax?: number;
  expectedDurationMinutes?: number;
  currentEditableVersionId?: string;
  versions: Array<{
    versionId: string;
    versionNo: string;
    releaseStatus: string;
    updatedAt: string;
  }>;
}

export interface CreatorVersionCreateDTO {
  sourceVersionId?: string;
}

export interface CreatorVersionWorkspaceVO {
  versionId: string;
  scriptId: string;
  completionRate: number;
  roleCount: number;
  plotNodeCount: number;
  plotBranchCount: number;
  clueCount: number;
  releaseStatus: string;
  lastSavedAt: string;
  plotNodes: Array<{
    nodeId: string;
    nodeType: string;
    stageOrder: number;
    summary: string;
  }>;
  plotBranches: Array<{
    branchId: string;
    fromNodeId: string;
    toNodeId: string;
    triggerRule: string;
  }>;
  roleDefinitions: Array<{
    roleId: string;
    roleName: string;
    roleType: 'PLAYER' | 'AI_NPC';
    publicSetting: string;
    privateSetting: string;
    speakingStyle: string;
    goals: string[];
    taboos: string[];
  }>;
  clueDefinitions: Array<{
    clueId: string;
    title: string;
    revealStageId: string;
    visibilityRule: string;
    verifyRule: string;
  }>;
}

export interface RoleDefinitionSaveDTO {
  versionId: string;
  roles: Array<{
    roleId?: string;
    roleName: string;
    roleType: 'PLAYER' | 'AI_NPC';
    publicSetting: string;
    privateSetting?: string;
    speakingStyle?: string;
    goals?: string[];
    taboos?: string[];
  }>;
}

export interface PlotGraphSaveDTO {
  versionId: string;
  nodes: Array<{
    nodeId: string;
    nodeType: string;
    stageOrder: number;
    summary: string;
  }>;
  branches: Array<{
    branchId: string;
    fromNodeId: string;
    toNodeId: string;
    triggerRule: string;
  }>;
}

export interface ClueDefinitionSaveDTO {
  versionId: string;
  clues: Array<{
    clueId?: string;
    title: string;
    revealStageId: string;
    visibilityRule: string;
    verifyRule?: string;
  }>;
}

export interface CreatorAiAssistTaskDTO {
  scriptId?: string;
  scriptVersionId?: string;
  assistType: string;
  scene?: string;
  contextPayload?: Record<string, unknown>;
  worldType: string;
  sourceText?: string;
  instruction: string;
  constraints?: string[];
  modelConfigId?: string;
}

export interface CreatorAiAssistResult {
  taskId?: LarpId;
  requestId?: string;
  assistType?: string;
  suggestions: string[];
  riskNotes?: string[];
  operationMode?: string;
  structuredPayload?: Record<string, unknown>;
  riskFlag?: string;
  confidenceLevel?: string;
}

export interface ScriptReleaseDTO {
  versionId: string;
  releaseNote?: string;
  enableMatching?: boolean;
}

export interface ScriptReleaseResult {
  versionId: string;
  releaseStatus: string;
  reviewRequired: boolean;
}

export interface AdminReviewQueueQuery {
  reviewStatus?: string;
  keyword?: string;
  creatorId?: string;
  pageNo?: number;
  pageSize?: number;
}

export interface AdminReviewQueueItem {
  scriptId: string;
  versionId: string;
  title: string;
  creatorId: string;
  reviewStatus: string;
  submittedAt: string;
}

export interface ReviewDecisionDTO {
  versionId: string;
  decision: 'APPROVE' | 'REJECT' | 'RETURN_FOR_UPDATE';
  reason?: string;
}

export interface ReviewDecisionResult {
  scriptId: string;
  versionId: string;
  reviewStatus: string;
  effectiveAt: string;
}

export interface AdminRiskEventQuery {
  riskType?: string;
  scriptId?: string;
  sessionStatus?: string;
  pageNo?: number;
  pageSize?: number;
}

export interface AdminRiskEventVO {
  riskEventId: string;
  sessionId: string;
  riskType: string;
  scriptId: string;
  sessionStatus: string;
  occurredAt: string;
  summary: string;
}

export interface AdminSessionDetailVO {
  sessionId: string;
  roomId: string;
  scriptId: string;
  sessionStatus: string;
  currentStageId: string;
  riskSummary: string;
  recentEvents: Array<{
    eventId: string;
    summary: string;
    occurredAt: string;
  }>;
}

export interface AiModelConfigVO {
  id: string;
  displayName: string;
  provider: string;
  baseUrl: string;
  apiKeyMasked: string;
  modelName: string;
  temperature?: number;
  timeoutSeconds?: number;
  enabled: boolean;
  isDefault: boolean;
  createTime?: string;
  updateTime?: string;
}

export interface AiModelConfigSaveDTO {
  id?: string;
  displayName: string;
  provider: string;
  baseUrl: string;
  apiKey?: string;
  modelName: string;
  temperature?: number;
  timeoutSeconds?: number;
  enabled?: boolean;
  isDefault?: boolean;
}
