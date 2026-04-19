import { describe, expect, it } from 'vitest';

import {
  buildCreatorWorkflowActions,
  getCreatorDraftRoute,
  getCreatorCreatedRoute,
} from './creator-workflow';

describe('creator-workflow', () => {
  it('builds the full creator workbench actions in documented order', () => {
    const actions = buildCreatorWorkflowActions('2001');

    expect(actions.map((item) => item.label)).toEqual([
      '版本总览',
      '角色设定',
      '剧情编排',
      '线索定义',
      '发布申请',
    ]);
    expect(actions.map((item) => item.to)).toEqual([
      '/creator/script-versions/2001/overview',
      '/creator/script-versions/2001/roles',
      '/creator/script-versions/2001/plot',
      '/creator/script-versions/2001/clues',
      '/creator/script-versions/2001/release',
    ]);
    expect(actions.map((item) => item.key)).not.toContain('ai-assist');
  });

  it('routes a newly created script directly into the creator workbench when a draft version exists', () => {
    expect(getCreatorCreatedRoute('1001', '2001')).toBe('/creator/script-versions/2001/overview');
  });

  it('falls back to script detail when no editable version is available yet', () => {
    expect(getCreatorDraftRoute({ scriptId: '1001' })).toBe('/creator/scripts/1001');
  });
});
