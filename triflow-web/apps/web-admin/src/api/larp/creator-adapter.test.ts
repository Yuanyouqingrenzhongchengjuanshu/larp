import { describe, expect, it } from 'vitest';

import {
  normalizeCreatorScriptDetail,
  normalizeCreatorScriptPage,
  normalizeCreatorVersionWorkspace,
} from './creator-adapter';

describe('creator-adapter', () => {
  it('normalizes creator script page records from backend page shape', () => {
    const result = normalizeCreatorScriptPage({
      records: [
        {
          currentVersionId: 2001,
          publishStatus: 'DRAFT',
          scriptId: 1001,
          theme: '宫廷疑案',
          title: '锦衣夜宴',
          updateTime: '2026-04-10T10:00:00',
          worldType: '架空古风',
        },
      ],
      totalRow: 1,
    });

    expect(result.total).toBe(1);
    expect(result.items).toEqual([
      {
        latestVersionId: '2001',
        scriptId: '1001',
        status: 'DRAFT',
        theme: '宫廷疑案',
        title: '锦衣夜宴',
        updatedAt: '2026-04-10T10:00:00',
        worldType: '架空古风',
      },
    ]);
  });

  it('normalizes creator script detail from backend field names', () => {
    const result = normalizeCreatorScriptDetail({
      currentEditableVersionId: 2001,
      publishStatus: 'DRAFT',
      expectedDurationMinutes: 90,
      playerCountMax: 4,
      playerCountMin: 3,
      scriptId: 1001,
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      theme: '宫廷疑案',
      title: '锦衣夜宴',
      versions: [
        {
          releaseStatus: 'DRAFT',
          updatedAt: '2026-04-10T10:00:00',
          versionId: 2001,
          versionNo: 'v1',
        },
      ],
      worldType: '架空古风',
    });

    expect(result).toEqual({
      currentEditableVersionId: '2001',
      expectedDurationMinutes: 90,
      playerCountMax: 4,
      playerCountMin: 3,
      scriptId: '1001',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      theme: '宫廷疑案',
      title: '锦衣夜宴',
      versions: [
        {
          releaseStatus: 'DRAFT',
          updatedAt: '2026-04-10T10:00:00',
          versionId: '2001',
          versionNo: 'v1',
        },
      ],
      worldType: '架空古风',
    });
  });

  it('normalizes legacy NPC role types into creator AI NPC roles', () => {
    const result = normalizeCreatorVersionWorkspace({
      roleDefinitions: [
        {
          roleId: 'npc-watchman-aqi',
          roleName: '更夫阿戚',
          roleType: 'NPC',
        },
      ],
    });

    expect(result.roleDefinitions).toEqual([
      expect.objectContaining({
        roleId: 'npc-watchman-aqi',
        roleName: '更夫阿戚',
        roleType: 'AI_NPC',
      }),
    ]);
  });
});
