import type { RouteRecordRaw } from 'vue-router';

import type {
  ComponentRecordType,
  GenerateMenuAndRoutesOptions,
  RouteRecordStringComponent,
} from '@vben-core/typings';

import { mapTree } from '@vben-core/shared/utils';

/**
 * Generate routes from backend menu data.
 */
async function generateRoutesByBackend(
  options: GenerateMenuAndRoutesOptions,
): Promise<RouteRecordRaw[]> {
  const { fetchMenuListAsync, layoutMap = {}, pageMap = {} } = options;

  try {
    const menuRoutes = await fetchMenuListAsync?.();
    if (!menuRoutes) {
      return [];
    }

    const normalizePageMap: ComponentRecordType = {};

    for (const [key, value] of Object.entries(pageMap)) {
      normalizePageMap[normalizeViewPath(key)] = value;
    }

    const { routes: validMenuRoutes } = pruneInvalidRoutes(
      menuRoutes,
      layoutMap,
      normalizePageMap,
    );

    return convertRoutes(validMenuRoutes, layoutMap, normalizePageMap);
  } catch (error) {
    console.error(error);
    throw error;
  }
}

function convertRoutes(
  routes: RouteRecordStringComponent[],
  layoutMap: ComponentRecordType,
  pageMap: ComponentRecordType,
): RouteRecordRaw[] {
  return mapTree(routes, (node) => {
    const route = node as unknown as RouteRecordRaw;
    const { component, name } = node;

    if (!name) {
      console.error('route name is required', route);
    }

    if (component && layoutMap[component]) {
      route.component = layoutMap[component];
    } else if (component) {
      const pageKey = getPageKey(component);
      if (pageMap[pageKey]) {
        route.component = pageMap[pageKey];
      }
    }

    return route;
  });
}

function pruneInvalidRoutes(
  routes: RouteRecordStringComponent[],
  layoutMap: ComponentRecordType,
  pageMap: ComponentRecordType,
): {
  invalidPageKeys: string[];
  routes: RouteRecordStringComponent[];
} {
  const invalidPageKeys: string[] = [];

  const validRoutes = routes.flatMap((route) => {
    const childResult = route.children
      ? pruneInvalidRoutes(route.children, layoutMap, pageMap)
      : { invalidPageKeys: [], routes: [] };

    invalidPageKeys.push(...childResult.invalidPageKeys);

    const nextRoute: RouteRecordStringComponent = {
      ...route,
      children: childResult.routes,
    };

    if (!route.component) {
      return nextRoute.children && nextRoute.children.length > 0
        ? [nextRoute]
        : [];
    }

    const pageKey = getPageKey(route.component);
    const hasValidComponent =
      !!layoutMap[route.component] || !!pageMap[pageKey];

    if (hasValidComponent) {
      return [nextRoute];
    }

    invalidPageKeys.push(pageKey);

    if (nextRoute.children && nextRoute.children.length > 0) {
      return [
        {
          ...nextRoute,
          component: undefined,
        },
      ];
    }

    return [];
  });

  return {
    invalidPageKeys,
    routes: validRoutes,
  };
}

function getPageKey(component: string) {
  const normalizePath = normalizeViewPath(component);
  return normalizePath.endsWith('.vue')
    ? normalizePath
    : `${normalizePath}.vue`;
}

function normalizeViewPath(path: string): string {
  const normalizedPath = path.replace(/^(\.\/|\.\.\/)+/, '');
  const viewPath = normalizedPath.startsWith('/')
    ? normalizedPath
    : `/${normalizedPath}`;

  return viewPath.replace(/^\/views/, '');
}

export { generateRoutesByBackend };
