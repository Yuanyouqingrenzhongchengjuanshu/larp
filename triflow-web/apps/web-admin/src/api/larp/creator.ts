import type {
  AiModelConfigSaveDTO,
  AiModelConfigVO,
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

import {
  normalizeCreatorScriptDetail,
  normalizeCreatorScriptPage,
  normalizeCreatorVersionWorkspace,
} from './creator-adapter';

const CREATOR_BASE_URL = '/larp/creator';
const AI_MODEL_CONFIG_URL = `${CREATOR_BASE_URL}/ai-model-configs`;

export type {
  AiModelConfigSaveDTO,
  AiModelConfigVO,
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
  const response = await requestClient.post<
    number | string | { versionId: string }
  >(`${CREATOR_BASE_URL}/scripts/${scriptId}/versions`, data ?? {});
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

export async function getAiModelConfigs() {
  return requestClient.get<AiModelConfigVO[]>(AI_MODEL_CONFIG_URL);
}

export async function saveAiModelConfig(data: AiModelConfigSaveDTO) {
  return requestClient.post<AiModelConfigVO>(AI_MODEL_CONFIG_URL, data);
}

export async function deleteAiModelConfig(id: string) {
  return requestClient.delete<null>(`${AI_MODEL_CONFIG_URL}/${id}`);
}

export async function setDefaultAiModelConfig(id: string) {
  return requestClient.post<null>(`${AI_MODEL_CONFIG_URL}/${id}/set-default`);
}

export async function useSystemDefaultAiModel() {
  return requestClient.post<null>(`${AI_MODEL_CONFIG_URL}/use-system-default`);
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
