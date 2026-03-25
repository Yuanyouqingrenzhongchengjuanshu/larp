import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import { describe, expect, it } from 'vitest';

const currentDir = dirname(fileURLToPath(import.meta.url));
const sqlPath = resolve(
  currentDir,
  '../../../../../../triflow-server/sql/init.sql',
);
const patchSqlPath = resolve(
  currentDir,
  '../../../../../../triflow-server/sql/larp_menu_patch.sql',
);
const initSql = readFileSync(sqlPath, 'utf8');
const patchSql = readFileSync(patchSqlPath, 'utf8');

const sqlFixtures = [initSql, patchSql];

describe('larp menu sql', () => {
  it('declares backend menu routes for the main larp pages', () => {
    const requiredEntries = [
      '/larp/home',
      '/larp/home/index',
      '/player/lobby',
      '/larp/player/lobby/index',
      '/player/scripts/:scriptId',
      '/larp/player/script-detail/index',
      '/player/matching/:ticketId',
      '/larp/player/matching/index',
      '/player/rooms/:roomId/opening',
      '/larp/player/opening/index',
      '/player/sessions/:sessionId',
      '/larp/player/session/index',
      '/player/sessions/:sessionId/settlement',
      '/larp/player/settlement/index',
      '/creator/scripts',
      '/larp/creator/scripts/index',
      '/creator/script-versions/:versionId/plot',
      '/larp/creator/version-plot/index',
      '/admin/review-queue',
      '/larp/admin/review-queue/index',
      '/admin/risk-events',
      '/larp/admin/risk-events/index',
    ];

    sqlFixtures.forEach((content) => {
      requiredEntries.forEach((entry) => {
        expect(content).toContain(entry);
      });
    });
  });

  it('includes page-level permission keys for player, creator and admin flows', () => {
    const permissions = [
      'larp:platform:home',
      'larp:player:lobby',
      'larp:player:script:detail',
      'larp:player:matching',
      'larp:creator:scripts:list',
      'larp:creator:version:plot',
      'larp:admin:review-queue:list',
      'larp:admin:risk-events:list',
    ];

    sqlFixtures.forEach((content) => {
      permissions.forEach((permission) => {
        expect(content).toContain(permission);
      });
    });
  });

  it('grants larp menus to seeded roles through role-menu initialization', () => {
    const initPatterns = [
      /\(\d+,\s*1,\s*7200,\s*NULL\)/,
      /\(\d+,\s*1,\s*7230,\s*NULL\)/,
      /\(\d+,\s*2,\s*7200,\s*NULL\)/,
      /\(\d+,\s*2,\s*7230,\s*NULL\)/,
      /\(\d+,\s*3,\s*7200,\s*NULL\)/,
      /\(\d+,\s*3,\s*7210,\s*NULL\)/,
      /\(\d+,\s*3,\s*7220,\s*NULL\)/,
    ];

    initPatterns.forEach((pattern) => {
      expect(initSql).toMatch(pattern);
    });

    [
      /\(1,\s*7200,\s*NULL\)/,
      /\(1,\s*7230,\s*NULL\)/,
      /\(2,\s*7200,\s*NULL\)/,
      /\(2,\s*7230,\s*NULL\)/,
      /\(3,\s*7200,\s*NULL\)/,
      /\(3,\s*7210,\s*NULL\)/,
      /\(3,\s*7220,\s*NULL\)/,
    ].forEach((pattern) => {
      expect(patchSql).toMatch(pattern);
    });
  });
});
