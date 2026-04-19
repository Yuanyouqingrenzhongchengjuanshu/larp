import { defineOverridesPreferences } from '@vben/preferences';

import {
  LARP_DEFAULT_HOME_PATH,
  LARP_PROJECT_NAME,
} from '#/larp/branding';

export const LARP_THEME_BUILTIN_TYPE = 'custom';
export const LARP_THEME_PRIMARY_COLOR = 'hsl(39 49% 52%)';
export const LARP_THEME_WARNING_COLOR = 'hsl(37 58% 46%)';
export const LEGACY_THEME_BUILTIN_TYPE = 'default';
export const LEGACY_THEME_PRIMARY_COLOR = 'hsl(212 100% 45%)';
export const LEGACY_THEME_WARNING_COLOR = 'hsl(42 84% 61%)';

/**
 * @description 项目配置文件
 * 只需要覆盖项目中的一部分配置，不需要的配置不用覆盖，会自动使用默认配置
 * !!! 更改配置后请清空缓存，否则可能不生效
 */
export const overridesPreferences = defineOverridesPreferences({
  // overrides
  app: {
    accessMode: 'backend',
    defaultHomePath: LARP_DEFAULT_HOME_PATH,
    name: LARP_PROJECT_NAME,
  },
  logo: {
    enable: true,
    fit: 'contain',
    source: '/logo.svg',
    sourceDark: '/logo-dark.svg',
  },
  copyright: {
    companyName: LARP_PROJECT_NAME,
    companySiteLink: 'https://github.com/glowxq/triflow',
    date: '2025',
  },
  theme: {
    builtinType: LARP_THEME_BUILTIN_TYPE,
    colorPrimary: LARP_THEME_PRIMARY_COLOR,
    colorWarning: LARP_THEME_WARNING_COLOR,
  },
});
