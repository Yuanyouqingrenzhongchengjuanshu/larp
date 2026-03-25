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

import { requestClient } from '#/api/request';

const CREATOR_BASE_URL = '/larp/creator';

export async function getCreatorScriptPage(params?: CreatorScriptPageQuery) {
  return requestClient.get<LarpPageResult<CreatorScriptCard>>(
    `${CREATOR_BASE_URL}/scripts`,
    { params },
  );
}

export async function createCreatorScript(data: CreatorScriptCreateDTO) {
  return requestClient.post<CreatorScriptCreateResult>(
    `${CREATOR_BASE_URL}/scripts`,
    data,
  );
}

export async function getCreatorScriptDetail(scriptId: string) {
  return requestClient.get<CreatorScriptDetail>(
    `${CREATOR_BASE_URL}/scripts/${scriptId}`,
  );
}

export async function createCreatorVersion(
  scriptId: string,
  data?: CreatorVersionCreateDTO,
) {
  return requestClient.post<{ versionId: string }>(
    `${CREATOR_BASE_URL}/scripts/${scriptId}/versions`,
    data ?? {},
  );
}

export async function getCreatorVersionWorkspace(versionId: string) {
  return requestClient.get<CreatorVersionWorkspaceVO>(
    `${CREATOR_BASE_URL}/script-versions/${versionId}/overview`,
  );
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
