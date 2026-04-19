import { describe, expect, it } from 'vitest';

import {
  buildLarpHomeActions,
  canViewLarpAdminReview,
} from '#/views/larp/home/home-actions';

describe('larp home actions', () => {
  it('shows only the entry actions allowed by access codes', () => {
    expect(
      buildLarpHomeActions([
        'larp:platform:home',
        'larp:player:lobby',
        'larp:creator:scripts:list',
      ]),
    ).toEqual([
      {
        label: '进入玩家大厅',
        to: '/player/lobby',
        type: 'primary',
      },
      {
        label: '进入创作台',
        to: '/creator/scripts',
      },
    ]);
  });

  it('keeps the governance entry only when the user can access it', () => {
    expect(
      buildLarpHomeActions([
        'larp:platform:home',
        'larp:player:lobby',
        'larp:admin:review-queue:list',
      ]),
    ).toEqual([
      {
        label: '进入玩家大厅',
        to: '/player/lobby',
        type: 'primary',
      },
      {
        label: '进入审核队列',
        to: '/admin/review-queue',
      },
    ]);
  });

  it('uses the review permission as the home governance-card gate', () => {
    expect(
      canViewLarpAdminReview([
        'larp:platform:home',
        'larp:player:lobby',
      ]),
    ).toBe(false);

    expect(
      canViewLarpAdminReview([
        'larp:platform:home',
        'larp:admin:review-queue:list',
      ]),
    ).toBe(true);
  });
});
