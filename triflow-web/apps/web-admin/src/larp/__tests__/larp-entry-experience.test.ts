import { describe, expect, it } from 'vitest';

import {
  LARP_THEME_BUILTIN_TYPE,
  LARP_THEME_PRIMARY_COLOR,
  overridesPreferences,
} from '#/preferences';
import { coreRoutes } from '#/router/routes/core';
import dashboardRoutes from '#/router/routes/modules/dashboard';

import {
  LARP_DEFAULT_HOME_PATH,
  LARP_PROJECT_NAME,
  resolveLarpHomePath,
} from '../branding';
import {
  readPersistedLarpAccess,
  restorePersistedLarpAccess,
} from '../auth-storage';
import { getLarpDefaultContentFullscreenPreferences } from '../layout-preferences';

function createStorage(entries: Record<string, string>) {
  const keys = Object.keys(entries);

  return {
    getItem(key: string) {
      return entries[key] ?? null;
    },
    key(index: number) {
      return keys[index] ?? null;
    },
    length: keys.length,
  };
}

describe('larp entry experience', () => {
  it('routes the app root to the larp platform home page', () => {
    const rootRoute = coreRoutes.find((route) => route.path === '/');

    expect(rootRoute?.redirect).toBe(LARP_DEFAULT_HOME_PATH);
  });

  it('normalizes non-larp home paths back to the platform home', () => {
    expect(resolveLarpHomePath()).toBe(LARP_DEFAULT_HOME_PATH);
    expect(resolveLarpHomePath('/analytics')).toBe(LARP_DEFAULT_HOME_PATH);
    expect(resolveLarpHomePath('/workspace')).toBe(LARP_DEFAULT_HOME_PATH);
    expect(resolveLarpHomePath('/larp/home')).toBe('/larp/home');
    expect(resolveLarpHomePath('/player/lobby')).toBe('/player/lobby');
    expect(resolveLarpHomePath('/creator/scripts')).toBe('/creator/scripts');
    expect(resolveLarpHomePath('/admin/review-queue')).toBe(
      '/admin/review-queue',
    );
  });

  it('uses larp-specific product branding in preferences', () => {
    expect(overridesPreferences.app?.name).toBe(LARP_PROJECT_NAME);
    expect(overridesPreferences.app?.defaultHomePath).toBe(
      LARP_DEFAULT_HOME_PATH,
    );
    expect(overridesPreferences.copyright?.companyName).toBe(
      LARP_PROJECT_NAME,
    );
    expect(overridesPreferences.theme?.builtinType).toBe(
      LARP_THEME_BUILTIN_TYPE,
    );
    expect(overridesPreferences.theme?.colorPrimary).toBe(
      LARP_THEME_PRIMARY_COLOR,
    );
  });

  it('uses the existing content maximize preferences as the post-login default fullscreen mode', () => {
    expect(getLarpDefaultContentFullscreenPreferences()).toEqual({
      header: { hidden: true },
      sidebar: { hidden: true },
    });
  });

  it('does not pin the legacy analytics page as a default top tab', () => {
    const dashboardRoute = dashboardRoutes.find(
      (route) => route.name === 'Dashboard',
    );
    const analyticsRoute = dashboardRoute?.children?.find(
      (route) => route.name === 'Analytics',
    );

    expect(analyticsRoute?.meta?.affixTab).toBeUndefined();
  });

  it('restores persisted access tokens for deep-link reloads', () => {
    const storage = createStorage({
      'triflow-admin-1.0.0-dev-core-access': JSON.stringify({
        accessCodes: ['larp:player:session'],
        accessToken: 'demo-token',
      }),
    });
    const restored: { accessCodes?: string[]; accessToken?: null | string } = {};

    const didRestore = restorePersistedLarpAccess(
      {
        setAccessCodes(codes) {
          restored.accessCodes = codes;
        },
        setAccessToken(token) {
          restored.accessToken = token;
        },
      },
      storage,
    );

    expect(didRestore).toBe(true);
    expect(restored).toEqual({
      accessCodes: ['larp:player:session'],
      accessToken: 'demo-token',
    });
    expect(readPersistedLarpAccess(storage)).toEqual({
      accessCodes: ['larp:player:session'],
      accessToken: 'demo-token',
    });
  });

  it('ignores broken persisted access payloads', () => {
    const storage = createStorage({
      'triflow-admin-1.0.0-dev-core-access': '{"accessToken":',
    });

    expect(readPersistedLarpAccess(storage)).toBeNull();
  });
});
