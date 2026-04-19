export const LARP_PROJECT_NAME = '沉浸式国风剧本杀平台';

export const LARP_DEFAULT_HOME_PATH = '/larp/home';

export const LARP_AUTH_PAGE_TITLE = '连接剧本创作者、玩家与 AI 虚拟角色';

export const LARP_AUTH_PAGE_DESCRIPTION =
  '围绕创作、匹配、沉浸互动与动态剧情推进的统一入口。';

export const LARP_LOGIN_TITLE = '欢迎进入沉浸式国风剧本世界';

export const LARP_LOGIN_SUBTITLE =
  '登录后默认进入平台首页，继续创作、组队、互动与剧情推进。';

const LARP_HOME_PREFIXES = ['/admin', '/creator', '/larp', '/player', '/profile'];

export function resolveLarpHomePath(preferredPath?: string) {
  if (!preferredPath) {
    return LARP_DEFAULT_HOME_PATH;
  }

  return LARP_HOME_PREFIXES.some((prefix) => preferredPath.startsWith(prefix))
    ? preferredPath
    : LARP_DEFAULT_HOME_PATH;
}
