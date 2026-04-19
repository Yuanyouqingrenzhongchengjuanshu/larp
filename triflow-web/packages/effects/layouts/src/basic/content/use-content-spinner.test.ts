import { beforeEach, describe, expect, it, vi } from 'vitest';

type MockRoute = {
  meta: Record<string, unknown>;
};

const routerHooks = vi.hoisted(() => ({
  afterEach: [] as Array<(to: MockRoute) => boolean>,
  beforeEach: [] as Array<(to: MockRoute) => boolean>,
  onError: [] as Array<() => void>,
}));

vi.mock('@vben/preferences', () => ({
  preferences: {
    transition: {
      loading: true,
    },
  },
}));

vi.mock('vue-router', () => ({
  useRouter: () => ({
    afterEach: (handler: (to: MockRoute) => boolean) => {
      routerHooks.afterEach.push(handler);
    },
    beforeEach: (handler: (to: MockRoute) => boolean) => {
      routerHooks.beforeEach.push(handler);
    },
    onError: (handler: () => void) => {
      routerHooks.onError.push(handler);
    },
  }),
}));

import { useContentSpinner } from './use-content-spinner';

function buildRoute(meta: Record<string, unknown> = {}) {
  return { meta };
}

describe('useContentSpinner', () => {
  beforeEach(() => {
    routerHooks.beforeEach.length = 0;
    routerHooks.afterEach.length = 0;
    routerHooks.onError.length = 0;
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it('clears a stale spinner when the next navigation goes to an already loaded route', () => {
    const { spinning } = useContentSpinner();

    routerHooks.beforeEach[0]?.(buildRoute({ loaded: false }));
    expect(spinning.value).toBe(true);

    routerHooks.beforeEach[0]?.(buildRoute({ loaded: true }));
    expect(spinning.value).toBe(false);
  });

  it('stops spinning after navigation errors', () => {
    const { spinning } = useContentSpinner();

    routerHooks.beforeEach[0]?.(buildRoute({ loaded: false }));
    expect(spinning.value).toBe(true);

    routerHooks.onError[0]?.();
    expect(spinning.value).toBe(false);
  });

  it('stops spinning after the minimum loading time when navigation completes', () => {
    vi.useFakeTimers();
    vi.spyOn(performance, 'now')
      .mockReturnValueOnce(100)
      .mockReturnValueOnce(200);

    const { spinning } = useContentSpinner();

    routerHooks.beforeEach[0]?.(buildRoute({ loaded: false }));
    expect(spinning.value).toBe(true);

    routerHooks.afterEach[0]?.(buildRoute({ loaded: false }));
    expect(spinning.value).toBe(true);

    vi.advanceTimersByTime(400);
    expect(spinning.value).toBe(false);
  });
});
