import type {
  CreatorScriptCard,
  CreatorScriptDetail,
  CreatorVersionWorkspaceVO,
  LarpId,
  LarpPageResult,
} from './types';

interface RawCreatorScriptCard {
  currentVersionId?: LarpId;
  latestVersionId?: LarpId;
  publishStatus?: string;
  scriptId?: LarpId;
  status?: string;
  theme?: string;
  title?: string;
  updateTime?: string;
  updatedAt?: string;
  worldType?: string;
}

interface RawCreatorVersionSummary {
  releaseStatus?: string;
  updatedAt?: string;
  versionId?: LarpId;
  versionNo?: string;
}

interface RawCreatorScriptDetail {
  currentEditableVersionId?: LarpId;
  expectedDurationMinutes?: number;
  playerCountMax?: number;
  playerCountMin?: number;
  publishStatus?: string;
  scriptId?: LarpId;
  status?: string;
  summary?: string;
  theme?: string;
  title?: string;
  versions?: RawCreatorVersionSummary[];
  worldType?: string;
}

interface RawCreatorVersionWorkspace {
  clueCount?: number;
  clueDefinitions?: Array<{
    clueId?: LarpId;
    revealStageId?: LarpId;
    title?: string;
    verifyRule?: string;
    visibilityRule?: string;
  }>;
  completionRate?: number;
  lastSavedAt?: string;
  plotBranches?: Array<{
    branchId?: LarpId;
    fromNodeId?: LarpId;
    toNodeId?: LarpId;
    triggerRule?: string;
  }>;
  plotBranchCount?: number;
  plotNodes?: Array<{
    nodeId?: LarpId;
    nodeType?: string;
    stageOrder?: number;
    summary?: string;
  }>;
  plotNodeCount?: number;
  releaseStatus?: string;
  roleDefinitions?: Array<{
    goals?: string[];
    privateSetting?: string;
    publicSetting?: string;
    roleId?: LarpId;
    roleName?: string;
    roleType?: string;
    speakingStyle?: string;
    taboos?: string[];
  }>;
  roleCount?: number;
  scriptId?: LarpId;
  versionId?: LarpId;
}

interface RawLarpPageResult<T> {
  items?: T[];
  records?: T[];
  total?: number;
  totalRow?: number;
}

function normalizeId(value?: LarpId) {
  return value === undefined || value === null ? undefined : String(value);
}

function normalizeCreatorRoleType(value?: string): 'PLAYER' | 'AI_NPC' {
  const normalized = (value ?? '').trim().replace(/\s+/g, '_').toUpperCase();
  return normalized === 'NPC' || normalized === 'AI_NPC' ? 'AI_NPC' : 'PLAYER';
}

export function normalizeCreatorScriptCard(raw: RawCreatorScriptCard): CreatorScriptCard {
  return {
    latestVersionId: normalizeId(raw.latestVersionId ?? raw.currentVersionId),
    scriptId: normalizeId(raw.scriptId) ?? '',
    status: raw.status ?? raw.publishStatus ?? '待确认',
    theme: raw.theme ?? '待确认',
    title: raw.title ?? '待确认',
    updatedAt: raw.updatedAt ?? raw.updateTime ?? '',
    worldType: raw.worldType ?? '待确认',
  };
}

export function normalizeCreatorScriptPage(
  raw: RawLarpPageResult<RawCreatorScriptCard>,
): LarpPageResult<CreatorScriptCard> {
  const records = Array.isArray(raw.items)
    ? raw.items
    : Array.isArray(raw.records)
      ? raw.records
      : [];

  const items = records.map((record) => normalizeCreatorScriptCard(record));
  const total = Number(raw.total ?? raw.totalRow ?? items.length);

  return {
    items,
    total,
  };
}

export function normalizeCreatorScriptDetail(
  raw: RawCreatorScriptDetail,
): CreatorScriptDetail {
  return {
    currentEditableVersionId: normalizeId(raw.currentEditableVersionId),
    expectedDurationMinutes: raw.expectedDurationMinutes,
    playerCountMax: raw.playerCountMax,
    playerCountMin: raw.playerCountMin,
    scriptId: normalizeId(raw.scriptId) ?? '',
    status: raw.status ?? raw.publishStatus ?? '待确认',
    summary: raw.summary,
    theme: raw.theme ?? '待确认',
    title: raw.title ?? '待确认',
    versions: Array.isArray(raw.versions)
      ? raw.versions.map((version) => ({
          releaseStatus: version.releaseStatus ?? '待确认',
          updatedAt: version.updatedAt ?? '',
          versionId: normalizeId(version.versionId) ?? '',
          versionNo: version.versionNo ?? '待确认',
        }))
      : [],
    worldType: raw.worldType ?? '待确认',
  };
}

export function normalizeCreatorVersionWorkspace(
  raw: RawCreatorVersionWorkspace,
): CreatorVersionWorkspaceVO {
  return {
    clueCount: raw.clueCount ?? 0,
    clueDefinitions: Array.isArray(raw.clueDefinitions)
      ? raw.clueDefinitions.map((clue) => ({
          clueId: normalizeId(clue.clueId) ?? '',
          revealStageId: normalizeId(clue.revealStageId) ?? '',
          title: clue.title ?? '',
          verifyRule: clue.verifyRule ?? '',
          visibilityRule: clue.visibilityRule ?? '',
        }))
      : [],
    completionRate: raw.completionRate ?? 0,
    lastSavedAt: raw.lastSavedAt ?? '',
    plotBranches: Array.isArray(raw.plotBranches)
      ? raw.plotBranches.map((branch) => ({
          branchId: normalizeId(branch.branchId) ?? '',
          fromNodeId: normalizeId(branch.fromNodeId) ?? '',
          toNodeId: normalizeId(branch.toNodeId) ?? '',
          triggerRule: branch.triggerRule ?? '',
        }))
      : [],
    plotBranchCount: raw.plotBranchCount ?? 0,
    plotNodes: Array.isArray(raw.plotNodes)
      ? raw.plotNodes.map((node) => ({
          nodeId: normalizeId(node.nodeId) ?? '',
          nodeType: node.nodeType ?? '',
          stageOrder: node.stageOrder ?? 0,
          summary: node.summary ?? '',
        }))
      : [],
    plotNodeCount: raw.plotNodeCount ?? 0,
    releaseStatus: raw.releaseStatus ?? '待确认',
    roleDefinitions: Array.isArray(raw.roleDefinitions)
      ? raw.roleDefinitions.map((role) => ({
          goals: Array.isArray(role.goals) ? role.goals : [],
          privateSetting: role.privateSetting ?? '',
          publicSetting: role.publicSetting ?? '',
          roleId: normalizeId(role.roleId) ?? '',
          roleName: role.roleName ?? '',
          roleType: normalizeCreatorRoleType(role.roleType),
          speakingStyle: role.speakingStyle ?? '',
          taboos: Array.isArray(role.taboos) ? role.taboos : [],
        }))
      : [],
    roleCount: raw.roleCount ?? 0,
    scriptId: normalizeId(raw.scriptId) ?? '',
    versionId: normalizeId(raw.versionId) ?? '',
  };
}
