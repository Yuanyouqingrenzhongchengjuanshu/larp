export interface LarpHomeAction {
  label: string;
  to: string;
  type?: 'primary';
}

const PLAYER_LOBBY_CODE = 'larp:player:lobby';
const CREATOR_SCRIPTS_CODE = 'larp:creator:scripts:list';
export const ADMIN_REVIEW_QUEUE_CODE = 'larp:admin:review-queue:list';

export function canViewLarpAdminReview(accessCodes: string[]) {
  return accessCodes.includes(ADMIN_REVIEW_QUEUE_CODE);
}

export function buildLarpHomeActions(accessCodes: string[]): LarpHomeAction[] {
  const codeSet = new Set(accessCodes);
  const actions: LarpHomeAction[] = [];

  if (codeSet.has(PLAYER_LOBBY_CODE)) {
    actions.push({
      label: '进入玩家大厅',
      to: '/player/lobby',
      type: 'primary',
    });
  }

  if (codeSet.has(CREATOR_SCRIPTS_CODE)) {
    actions.push({
      label: '进入创作台',
      to: '/creator/scripts',
    });
  }

  if (canViewLarpAdminReview(accessCodes)) {
    actions.push({
      label: '进入审核队列',
      to: '/admin/review-queue',
    });
  }

  return actions;
}
