interface PersistedAccessState {
  accessCodes?: string[];
  accessToken?: null | string;
}

interface MinimalAccessStore {
  setAccessCodes: (codes: string[]) => void;
  setAccessToken: (token: null | string) => void;
}

interface MinimalStorageLike {
  getItem: (key: string) => null | string;
  key: (index: number) => null | string;
  length: number;
}

function resolveCoreAccessNamespace() {
  const env = import.meta.env.PROD ? 'prod' : 'dev';
  const namespace = import.meta.env.VITE_APP_NAMESPACE ?? 'triflow-admin';
  const version = import.meta.env.VITE_APP_VERSION ?? '1.0.0';

  return `${namespace}-${version}-${env}`;
}

function resolveCoreAccessCacheKey(storage: MinimalStorageLike) {
  const exactKey = `${resolveCoreAccessNamespace()}-core-access`;
  if (storage.getItem(exactKey)) {
    return exactKey;
  }

  const namespace = import.meta.env.VITE_APP_NAMESPACE ?? 'triflow-admin';
  for (let i = 0; i < storage.length; i++) {
    const key = storage.key(i);
    if (
      key &&
      key.startsWith(namespace) &&
      key.endsWith('-core-access') &&
      storage.getItem(key)
    ) {
      return key;
    }
  }

  return exactKey;
}

export function readPersistedLarpAccess(
  storage: MinimalStorageLike = localStorage,
): PersistedAccessState | null {
  const cacheKey = resolveCoreAccessCacheKey(storage);
  const cached = storage.getItem(cacheKey);
  if (!cached) {
    return null;
  }

  try {
    const parsed = JSON.parse(cached) as PersistedAccessState;
    if (!parsed?.accessToken) {
      return null;
    }

    return {
      accessCodes: Array.isArray(parsed.accessCodes) ? parsed.accessCodes : [],
      accessToken: parsed.accessToken,
    };
  } catch {
    return null;
  }
}

export function restorePersistedLarpAccess(
  accessStore: MinimalAccessStore,
  storage: MinimalStorageLike = localStorage,
) {
  const persisted = readPersistedLarpAccess(storage);
  if (!persisted?.accessToken) {
    return false;
  }

  accessStore.setAccessToken(persisted.accessToken);
  accessStore.setAccessCodes(persisted.accessCodes ?? []);

  return true;
}
