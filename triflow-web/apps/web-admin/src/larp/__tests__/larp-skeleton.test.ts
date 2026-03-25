import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import * as larpApi from '#/api/larp';
import routes from '#/router/routes/modules/larp';
import { useLarpStore } from '#/store/larp';

interface RouteLike {
  path: string;
  children?: RouteLike[];
}

function collectPaths(items: RouteLike[]): string[] {
  return items.flatMap((item) => [
    item.path,
    ...(item.children ? collectPaths(item.children) : []),
  ]);
}

describe('larp frontend skeleton', () => {
  it('declares the main player, creator and admin routes', () => {
    const paths = collectPaths(routes as RouteLike[]);

    expect(paths).toEqual(
      expect.arrayContaining([
        '/larp/home',
        '/player/lobby',
        '/player/matching/:ticketId',
        '/player/sessions/:sessionId',
        '/creator/scripts',
        '/creator/script-versions/:versionId/plot',
        '/admin/review-queue',
        '/admin/risk-events',
      ]),
    );
  });

  it('exports the main larp api methods', () => {
    expect(typeof larpApi.getPlayerScriptPage).toBe('function');
    expect(typeof larpApi.createMatchTicket).toBe('function');
    expect(typeof larpApi.getSessionContext).toBe('function');
    expect(typeof larpApi.getCreatorScriptPage).toBe('function');
    expect(typeof larpApi.createCreatorScript).toBe('function');
    expect(typeof larpApi.submitScriptRelease).toBe('function');
    expect(typeof larpApi.getAdminReviewQueue).toBe('function');
    expect(typeof larpApi.getAdminRiskEvents).toBe('function');
  });

  it('initializes page status and sample route context in store', () => {
    setActivePinia(createPinia());
    const store = useLarpStore();

    expect(store.pageStatusMap.playerLobby).toBe('READY');
    expect(store.pageStatusMap.creatorScripts).toBe('READY');
    expect(store.pageStatusMap.adminReviewQueue).toBe('READY');
    expect(store.sampleRouteParams.scriptId).toBe('script_demo_001');
    expect(store.sampleRouteParams.sessionId).toBe('session_demo_001');
  });
});
