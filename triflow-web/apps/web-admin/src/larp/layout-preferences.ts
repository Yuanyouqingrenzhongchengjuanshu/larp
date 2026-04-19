import { updatePreferences } from '@vben/preferences';

export function getLarpDefaultContentFullscreenPreferences() {
  return {
    header: {
      hidden: true,
    },
    sidebar: {
      hidden: true,
    },
  };
}

export function enableLarpDefaultContentFullscreen() {
  updatePreferences(getLarpDefaultContentFullscreenPreferences());
}
