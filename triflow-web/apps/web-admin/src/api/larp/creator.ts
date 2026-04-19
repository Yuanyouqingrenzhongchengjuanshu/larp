import type {
  ClueDefinitionSaveDTO,
  CreatorAiAssistResult,
  CreatorAiAssistTaskDTO,
  CreatorScriptCard,
  CreatorScriptCreateDTO,
  CreatorScriptCreateResult,
  CreatorScriptDetail,
  CreatorScriptPageQuery,
  CreatorVersionCreateDTO,
  CreatorVersionWorkspaceVO,
  LarpPageResult,
  PlotGraphSaveDTO,
  RoleDefinitionSaveDTO,
  ScriptReleaseDTO,
  ScriptReleaseResult,
} from './types';
import {
  normalizeCreatorScriptDetail,
  normalizeCreatorScriptPage,
  normalizeCreatorVersionWorkspace,
} from './creator-adapter';

import { requestClient } from '#/api/request';

const CREATOR_BASE_URL = '/larp/creator';

export type {
  ClueDefinitionSaveDTO,
  CreatorAiAssistResult,
  CreatorAiAssistTaskDTO,
  CreatorScriptCard,
  CreatorScriptCreateDTO,
  CreatorScriptCreateResult,
  CreatorScriptDetail,
  CreatorScriptPageQuery,
  CreatorVersionCreateDTO,
  CreatorVersionWorkspaceVO,
  PlotGraphSaveDTO,
  RoleDefinitionSaveDTO,
  ScriptReleaseDTO,
  ScriptReleaseResult,
} from './types';

export async function getCreatorScriptPage(params?: CreatorScriptPageQuery) {
  const result = await requestClient.get<LarpPageResult<CreatorScriptCard>>(
    `${CREATOR_BASE_URL}/scripts`,
    { params },
  );

  return normalizeCreatorScriptPage(result);
}

export async function createCreatorScript(data: CreatorScriptCreateDTO) {
  return requestClient.post<CreatorScriptCreateResult>(
    `${CREATOR_BASE_URL}/scripts`,
    data,
  );
}

export async function getCreatorScriptDetail(scriptId: string) {
  const result = await requestClient.get<CreatorScriptDetail>(
    `${CREATOR_BASE_URL}/scripts/${scriptId}`,
  );

  return normalizeCreatorScriptDetail(result);
}

export async function createCreatorVersion(
  scriptId: string,
  data?: CreatorVersionCreateDTO,
) {
  const response = await requestClient.post<{ versionId: string } | number | string>(
    `${CREATOR_BASE_URL}/scripts/${scriptId}/versions`,
    data ?? {},
  );
  if (typeof response === 'string' || typeof response === 'number') {
    return { versionId: String(response) };
  }
  return response;
}

export async function getCreatorVersionWorkspace(versionId: string) {
  const result = await requestClient.get<CreatorVersionWorkspaceVO>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/overview`,
  );

  return normalizeCreatorVersionWorkspace(result);
}

export async function saveVersionRoles(
  versionId: string,
  data: RoleDefinitionSaveDTO,
) {
  return requestClient.put<boolean>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/roles`,
    data,
  );
}

export async function savePlotGraph(versionId: string, data: PlotGraphSaveDTO) {
  return requestClient.put<boolean>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/plot-graph`,
    data,
  );
}

export async function saveVersionClues(
  versionId: string,
  data: ClueDefinitionSaveDTO,
) {
  return requestClient.put<boolean>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/clues`,
    data,
  );
}

export async function createAiAssistTask(data: CreatorAiAssistTaskDTO) {
  return requestClient.post<CreatorAiAssistResult>(
    `${CREATOR_BASE_URL}/ai-assist/tasks`,
    data,
    { timeout: 60_000 },
  );
}

export async function submitScriptRelease(
  versionId: string,
  data: ScriptReleaseDTO,
) {
  return requestClient.post<ScriptReleaseResult>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/release`,
    data,
  );
}
