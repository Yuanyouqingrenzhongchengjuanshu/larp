import { createPinia } from 'pinia';
import { flushPromises, mount } from '@vue/test-utils';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import ReviewQueuePage from '#/views/larp/admin/review-queue/index.vue';
import RiskEventsPage from '#/views/larp/admin/risk-events/index.vue';
import ScriptReviewPage from '#/views/larp/admin/script-review/index.vue';
import SessionDetailPage from '#/views/larp/admin/session-detail/index.vue';

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  routeState: {
    params: {} as Record<string, string>,
  },
  getAdminReviewQueue: vi.fn(),
  submitReviewDecision: vi.fn(),
  getAdminRiskEvents: vi.fn(),
  getAdminSessionDetail: vi.fn(),
}));

vi.mock('vue-router', () => ({
  useRoute: () => mocks.routeState,
  useRouter: () => ({
    push: mocks.push,
  }),
}));

vi.mock('#/api/larp/admin', () => ({
  getAdminReviewQueue: mocks.getAdminReviewQueue,
  submitReviewDecision: mocks.submitReviewDecision,
  getAdminRiskEvents: mocks.getAdminRiskEvents,
  getAdminSessionDetail: mocks.getAdminSessionDetail,
}));

function mountPage(component: Parameters<typeof mount>[0]) {
  return mount(component, {
    global: {
      plugins: [createPinia()],
      stubs: {
        RouterLink: {
          props: ['to'],
          template: '<a :data-to="to"><slot /></a>',
        },
      },
    },
  });
}

describe('larp admin main flow', () => {
  beforeEach(() => {
    mocks.push.mockReset();
    mocks.getAdminReviewQueue.mockReset();
    mocks.submitReviewDecision.mockReset();
    mocks.getAdminRiskEvents.mockReset();
    mocks.getAdminSessionDetail.mockReset();
    mocks.routeState.params = {};
  });

  it('renders review queue items from backend and opens review detail', async () => {
    mocks.getAdminReviewQueue.mockResolvedValue({
      items: [
        {
          scriptId: '1001',
          versionId: '2001',
          title: '锦衣夜宴',
          creatorId: 'creator-1',
          reviewStatus: 'PENDING_REVIEW',
          submittedAt: '2026-04-11T13:30:00',
        },
      ],
      total: 1,
    });

    const wrapper = mountPage(ReviewQueuePage);
    await flushPromises();

    expect(wrapper.text()).toContain('锦衣夜宴');
    expect(wrapper.text()).toContain('PENDING_REVIEW');

    await wrapper.get('[data-testid="open-review-1001"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/admin/scripts/1001/review');
  });

  it('loads review detail from the queue payload and submits a review decision', async () => {
    mocks.routeState.params = { scriptId: '1001' };
    mocks.getAdminReviewQueue.mockResolvedValue({
      items: [
        {
          scriptId: '1001',
          versionId: '2001',
          title: '锦衣夜宴',
          creatorId: 'creator-1',
          reviewStatus: 'PENDING_REVIEW',
          submittedAt: '2026-04-11T13:30:00',
        },
      ],
      total: 1,
    });
    mocks.submitReviewDecision.mockResolvedValue({
      scriptId: '1001',
      versionId: '2001',
      reviewStatus: 'RELEASED',
      effectiveAt: '2026-04-11T13:40:00',
    });

    const wrapper = mountPage(ScriptReviewPage);
    await flushPromises();

    expect(wrapper.text()).toContain('锦衣夜宴');
    expect(wrapper.text()).toContain('2001');

    await wrapper.get('[data-testid="review-decision"]').setValue('APPROVE');
    await wrapper.get('[data-testid="review-reason"]').setValue('主链路完整，可进入发布状态。');
    await wrapper.get('[data-testid="submit-review"]').trigger('click');
    await flushPromises();

    expect(mocks.submitReviewDecision).toHaveBeenCalledWith(
      '1001',
      expect.objectContaining({
        versionId: '2001',
        decision: 'APPROVE',
        reason: '主链路完整，可进入发布状态。',
      }),
    );
    expect(mocks.push).toHaveBeenCalledWith('/admin/review-queue');
  });

  it('renders risk events and opens session detail', async () => {
    mocks.getAdminRiskEvents.mockResolvedValue({
      items: [
        {
          riskEventId: 'risk-1',
          sessionId: '8001',
          riskType: 'CULTURE_HIGH_RISK',
          scriptId: '1001',
          sessionStatus: 'PLAYING',
          occurredAt: '2026-04-11T13:45:00',
          summary: 'AI 对礼制称谓给出高风险表述。',
        },
      ],
      total: 1,
    });

    const wrapper = mountPage(RiskEventsPage);
    await flushPromises();

    expect(wrapper.text()).toContain('CULTURE_HIGH_RISK');
    expect(wrapper.text()).toContain('AI 对礼制称谓给出高风险表述。');

    await wrapper.get('[data-testid="open-session-8001"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/admin/sessions/8001');
  });

  it('renders session detail with current stage, risk summary and recent events', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getAdminSessionDetail.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-investigation',
      riskSummary: '礼制称谓冲突已被标记，需要人工复核。',
      recentEvents: [
        {
          eventId: 'event-1',
          summary: '系统已记录关键记忆：血迹木牌与更夫口供形成关联。',
          occurredAt: '2026-04-11T13:46:00',
        },
      ],
    });

    const wrapper = mountPage(SessionDetailPage);
    await flushPromises();

    expect(wrapper.text()).toContain('stage-investigation');
    expect(wrapper.text()).toContain('礼制称谓冲突已被标记');
    expect(wrapper.text()).toContain('关键记忆');
  });
});
