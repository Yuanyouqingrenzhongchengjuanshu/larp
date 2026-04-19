export interface CreatorWorkflowAction {
  key: string;
  label: string;
  to: string;
}

export type CreatorWorkflowStep =
  | 'overview'
  | 'roles'
  | 'plot'
  | 'clues'
  | 'ai-assist'
  | 'release';

export function buildCreatorWorkflowActions(
  versionId: string,
): CreatorWorkflowAction[] {
  return [
    {
      key: 'overview',
      label: '版本总览',
      to: `/creator/script-versions/${versionId}/overview`,
    },
    {
      key: 'roles',
      label: '角色设定',
      to: `/creator/script-versions/${versionId}/roles`,
    },
    {
      key: 'plot',
      label: '剧情编排',
      to: `/creator/script-versions/${versionId}/plot`,
    },
    {
      key: 'clues',
      label: '线索定义',
      to: `/creator/script-versions/${versionId}/clues`,
    },
    {
      key: 'release',
      label: '发布申请',
      to: `/creator/script-versions/${versionId}/release`,
    },
  ];
}

export function getCreatorWorkbenchRoute(versionId: string, step: CreatorWorkflowStep = 'overview') {
  return `/creator/script-versions/${versionId}/${step}`;
}

export function getCreatorDraftRoute(options: {
  scriptId?: string | null;
  step?: CreatorWorkflowStep;
  versionId?: string | null;
}) {
  if (options.versionId) {
    return getCreatorWorkbenchRoute(options.versionId, options.step ?? 'overview');
  }
  if (options.scriptId) {
    return `/creator/scripts/${options.scriptId}`;
  }
  return '/creator/scripts';
}

export function getCreatorCreatedRoute(scriptId: string, initialVersionId?: string | null) {
  return getCreatorDraftRoute({
    scriptId,
    step: 'overview',
    versionId: initialVersionId,
  });
}
