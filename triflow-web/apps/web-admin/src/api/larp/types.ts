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
  fallbackSuggestion?: string;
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
  };
  openingNarrative: string;
  currentStageId: string;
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

export interface SessionContextVO {
  sessionId: string;
  roomId: string;
  scriptId: string;
  sessionStatus: string;
  currentStageId: string;
  roleName: string;
  visibleClues: Array<{
    clueId: string;
    title: string;
    status: string;
  }>;
  recentEvents: Array<{
    eventId: string;
    summary: string;
    occurredAt: string;
  }>;
}

export interface SessionActionDTO {
  actionType: 'DIALOGUE' | 'DECISION' | 'INVESTIGATE' | 'USE_CLUE';
  text?: string;
  targetId?: string;
  clueId?: string;
}

export interface SessionTimelineItem {
  eventId: string;
  eventType: string;
  summary: string;
  occurredAt: string;
}

export interface SessionSettlementVO {
  sessionId: string;
  endingTitle: string;
  endingSummary: string;
  campResult: string;
  roleResult: string;
  reviewHighlights: string[];
}

export interface CreatorScriptPageQuery {
  keyword?: string;
  status?: string;
  pageNo?: number;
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
  clueCount: number;
  releaseStatus: string;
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
  nodes: Array<Record<string, string>>;
  edges: Array<Record<string, string>>;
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
  scriptId: string;
  scriptVersionId: string;
  assistType: string;
  worldType: string;
  sourceText?: string;
  instruction: string;
  constraints?: string[];
}

export interface CreatorAiAssistResult {
  requestId: string;
  suggestions: string[];
  riskFlag: string;
  confidenceLevel: string;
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
