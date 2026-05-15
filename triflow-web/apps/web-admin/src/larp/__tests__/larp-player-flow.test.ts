import { createPinia } from 'pinia';
import { flushPromises, mount } from '@vue/test-utils';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import LobbyPage from '#/views/larp/player/lobby/index.vue';
import ScriptDetailPage from '#/views/larp/player/script-detail/index.vue';
import SettlementPage from '#/views/larp/player/settlement/index.vue';
import SessionPage from '#/views/larp/player/session/index.vue';

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  routeState: {
    params: {} as Record<string, string>,
  },
  getPlayerScriptPage: vi.fn(),
  getActivePlayerSession: vi.fn(),
  clearActivePlayerSession: vi.fn(),
  getSessionContext: vi.fn(),
  getSessionTimeline: vi.fn(),
  submitSessionAction: vi.fn(),
  getRoomOpening: vi.fn(),
  getSessionSettlement: vi.fn(),
  getPlayerScriptDetail: vi.fn(),
  createMatchTicket: vi.fn(),
  getMatchTicketDetail: vi.fn(),
  cancelMatchTicket: vi.fn(),
  speechSynthesis: {
    getVoices: vi.fn(() => []),
    speak: vi.fn(),
    cancel: vi.fn(),
    onvoiceschanged: null as null | (() => void),
  },
}));

vi.mock('vue-router', () => ({
  useRoute: () => mocks.routeState,
  useRouter: () => ({
    push: mocks.push,
  }),
}));

vi.mock('#/api/larp/player', () => ({
  getPlayerScriptPage: mocks.getPlayerScriptPage,
  getActivePlayerSession: mocks.getActivePlayerSession,
  clearActivePlayerSession: mocks.clearActivePlayerSession,
  getPlayerScriptDetail: mocks.getPlayerScriptDetail,
  createMatchTicket: mocks.createMatchTicket,
  getMatchTicketDetail: mocks.getMatchTicketDetail,
  cancelMatchTicket: mocks.cancelMatchTicket,
  getSessionContext: mocks.getSessionContext,
  getSessionTimeline: mocks.getSessionTimeline,
  submitSessionAction: mocks.submitSessionAction,
  getRoomOpening: mocks.getRoomOpening,
  getSessionSettlement: mocks.getSessionSettlement,
}));

function mountPage(component: Parameters<typeof mount>[0]) {
  return mount(component, {
    global: {
      plugins: [createPinia()],
    },
  });
}

describe('larp player main flow', () => {
  beforeEach(() => {
    vi.useRealTimers();
    mocks.push.mockReset();
    mocks.getPlayerScriptPage.mockReset();
    mocks.getActivePlayerSession.mockReset();
    mocks.clearActivePlayerSession.mockReset();
    mocks.getSessionContext.mockReset();
    mocks.getSessionTimeline.mockReset();
    mocks.submitSessionAction.mockReset();
    mocks.getRoomOpening.mockReset();
    mocks.getSessionSettlement.mockReset();
    mocks.getPlayerScriptDetail.mockReset();
    mocks.createMatchTicket.mockReset();
    mocks.getMatchTicketDetail.mockReset();
    mocks.cancelMatchTicket.mockReset();
    mocks.speechSynthesis.getVoices.mockReset();
    mocks.speechSynthesis.getVoices.mockReturnValue([]);
    mocks.speechSynthesis.speak.mockReset();
    mocks.speechSynthesis.cancel.mockReset();
    mocks.speechSynthesis.onvoiceschanged = null;
    mocks.routeState.params = {};
    mocks.getPlayerScriptPage.mockResolvedValue({ items: [], total: 0 });
    mocks.getActivePlayerSession.mockResolvedValue(null);
    mocks.clearActivePlayerSession.mockResolvedValue(undefined);
    vi.stubGlobal('fetch', vi.fn(() => Promise.resolve(new Response(''))));
    Object.defineProperty(window, 'speechSynthesis', {
      configurable: true,
      value: mocks.speechSynthesis,
    });
    mocks.getRoomOpening.mockResolvedValue({
      roomId: '7001',
      sessionId: '8001',
      scriptId: '1001',
      roomStatus: 'PLAYING',
      assignedRole: {
        roleId: '2001',
        roleName: '巡城录事',
      },
      openingNarrative: '夜巡已起，众人需在更房与账房之间理清线索。',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      stageGuidance: {
        objective: '先确认昨夜值夜链路是否被篡改。',
        nextStepHint: '优先从更夫和夜巡木牌切入。',
        suggestedActions: ['SPEAK', 'INSPECT'],
        suggestedTargets: ['更夫'],
        suggestedClues: ['夜巡木牌'],
      },
      visibleClues: [],
      npcSummaries: [
        {
          npcRoleId: '3001',
          roleName: '更夫',
          shortIntro: '负责夜巡报时，能补充更房到祠堂的动线。',
        },
      ],
    });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('renders session context and timeline from backend contracts', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: {
        roleId: '2001',
        roleName: '巡城录事',
        camp: '查明真相阵营',
      },
      visibleClues: [
        {
          clueId: 'night-watch-token',
          title: '夜巡木牌',
          status: 'VISIBLE',
        },
      ],
      allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
      recentEvents: [
        {
          eventId: 'evt-1',
          summary: '夜巡开始，系统提示更夫正在等候问询。',
          occurredAt: '2026-04-11T14:20:00',
        },
      ],
      stageGuidance: {
        objective: '先确认昨夜值夜链路是否被篡改。',
        nextStepHint: '优先从更夫和夜巡木牌切入。',
        suggestedActions: ['SPEAK', 'INSPECT'],
        suggestedTargets: ['更夫'],
        suggestedClues: ['夜巡木牌'],
      },
    });
    mocks.getSessionTimeline.mockResolvedValue([
      {
        id: '5101',
        eventType: 'SYSTEM',
        speakerType: 'SYSTEM',
        eventSummary: '夜巡开始，系统提示更夫正在等候问询。',
        createTime: '2026-04-11T14:20:00',
      },
    ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).toContain('巡城录事');
    expect(wrapper.text()).toContain('查明真相阵营');
    expect(wrapper.text()).toContain('夜巡导入');
    expect(wrapper.text()).toContain('夜巡木牌');
    expect(wrapper.text()).toContain('系统');
    expect(wrapper.text()).toContain('夜巡开始');
    expect(wrapper.get('[data-testid="session-immersive-scene"]').text()).toContain('Three.js 轻场景');
    expect(wrapper.get('[data-testid="session-immersive-scene"]').text()).toContain('夜巡导入');
    expect(wrapper.get('[data-testid="session-immersive-scene"]').text()).toContain('夜巡木牌');
    expect(wrapper.get('[data-testid="session-immersive-scene"]').text()).toContain('更夫');
    expect(wrapper.find('[data-testid="session-immersive-scene-canvas"]').exists()).toBe(true);
    expect(wrapper.get('[data-testid="session-composer"]').text()).toContain('先确认昨夜值夜链路是否被篡改。');
    expect(wrapper.get('[data-testid="session-composer"]').text()).toContain('下一步：优先从更夫和夜巡木牌切入。');
    await wrapper.get('[data-testid="session-guide-toggle"]').trigger('click');
    expect(wrapper.get('[data-testid="session-guide-panel"]').text()).toContain('阶段目标');
    expect(wrapper.get('[data-testid="session-guide-panel"]').text()).toContain('下一步建议');
    expect(wrapper.get('[data-testid="session-guide-panel"]').text()).toContain('推荐动作');
    expect(wrapper.text()).toContain('更夫');
  });

  it('keeps the session layout constrained and hides bulky guidance behind a collapsible sidebar card', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: {
        roleId: '2001',
        roleName: '巡城录事',
        camp: '查明真相阵营',
      },
      visibleClues: [],
      allowedActions: ['SPEAK', 'INSPECT'],
      recentEvents: [],
      stageGuidance: {
        objective: '先确认昨夜值夜链路是否被篡改。',
        nextStepHint: '优先从更夫和夜巡木牌切入。',
        suggestedActions: ['SPEAK', 'INSPECT'],
        suggestedTargets: ['更夫'],
        suggestedClues: ['夜巡木牌'],
      },
    });
    mocks.getSessionTimeline.mockResolvedValue([
      {
        id: '5101',
        eventType: 'SYSTEM',
        speakerType: 'SYSTEM',
        eventSummary: '夜巡开始，系统提示更夫正在等候问询。',
        createTime: '2026-04-11T14:20:00',
      },
    ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    const layout = wrapper.get('[data-testid="player-session-layout"]');
    expect(layout.classes()).toContain('h-[var(--vben-content-height)]');
    expect(layout.classes()).toContain('max-h-[var(--vben-content-height)]');

    const composer = wrapper.get('[data-testid="session-composer"]');
    expect(composer.text()).not.toContain('阶段目标');
    expect(composer.text()).not.toContain('下一步建议');
    expect(composer.text()).not.toContain('推荐动作');

    expect(wrapper.find('[data-testid="session-guide-panel"]').exists()).toBe(false);

    await wrapper.get('[data-testid="session-guide-toggle"]').trigger('click');

    const guidePanel = wrapper.get('[data-testid="session-guide-panel"]');
    expect(guidePanel.text()).toContain('阶段目标');
    expect(guidePanel.text()).toContain('下一步建议');
    expect(guidePanel.text()).toContain('推荐动作');
  });

  it('renders continue-game card from persisted active session', async () => {
    mocks.getActivePlayerSession.mockResolvedValue({
      sessionId: 8002,
      roomId: 7002,
      scriptId: 1001,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-investigation',
      currentStageName: '调查追问',
      lastActiveAt: '2026-04-17T14:20:00',
    });

    const wrapper = mountPage(LobbyPage);
    await flushPromises();

    expect(wrapper.text()).toContain('继续游戏');
    expect(wrapper.text()).toContain('Room #7002');

    const continueButton = wrapper.findAll('button').find(button => button.text().includes('继续游戏'));
    expect(continueButton).toBeDefined();
    await continueButton!.trigger('click');

    expect(mocks.push).toHaveBeenCalledWith('/player/sessions/8002');
  });

  it('hides continue-game card when the active session has already finished', async () => {
    mocks.getActivePlayerSession.mockResolvedValue({
      sessionId: 8003,
      roomId: 7003,
      scriptId: 1001,
      sessionStatus: 'FINISHED',
      currentStageId: 'stage-confrontation',
      currentStageName: '祠堂对质',
      lastActiveAt: '2026-04-17T14:35:00',
    });

    const wrapper = mountPage(LobbyPage);
    await flushPromises();

    expect(wrapper.text()).not.toContain('继续游戏');
    expect(wrapper.text()).not.toContain('Room #7003');
    expect(mocks.clearActivePlayerSession).toHaveBeenCalledTimes(1);
  });

  it('renders distinct player display names and role tags from timeline metadata', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: {
        roleId: '2001',
        roleName: '裴砚书',
        camp: '查明真相阵营',
      },
      visibleClues: [],
      allowedActions: ['SPEAK'],
      recentEvents: [],
    });
    mocks.getSessionTimeline.mockResolvedValue([
      {
        id: '5101',
        eventType: 'PLAYER_ACTION',
        speakerType: 'PLAYER',
        speakerRoleId: '2001',
        speakerDisplayName: 'Jack',
        speakerRoleName: '裴砚书',
        speakerAvatar: 'https://example.com/jack.png',
        eventSummary: '我先核对巡牌。',
        createTime: '2026-04-11T14:20:00',
      },
      {
        id: '5102',
        eventType: 'PLAYER_ACTION',
        speakerType: 'PLAYER',
        speakerRoleId: '2002',
        speakerDisplayName: 'Mask',
        speakerRoleName: '沈观澜',
        speakerAvatar: 'https://example.com/mask.png',
        eventSummary: '我补充账房口供。',
        createTime: '2026-04-11T14:21:00',
      },
    ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).toContain('Jack');
    expect(wrapper.text()).toContain('Mask');
    expect(wrapper.text()).toContain('裴砚书');
    expect(wrapper.text()).toContain('沈观澜');
    expect(wrapper.html()).toContain('https://example.com/jack.png');
    expect(wrapper.html()).toContain('https://example.com/mask.png');
  });

  it('submits a session action and refreshes the session state', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 3,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-opening',
        currentStageName: '夜巡导入',
        selfRole: { roleId: '2001', roleName: '巡城录事' },
        visibleClues: [{ clueId: 'night-watch-token', title: '夜巡木牌', status: 'VISIBLE' }],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [],
      })
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 4,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-investigation',
        currentStageName: '调查追问',
        selfRole: { roleId: '2001', roleName: '巡城录事' },
        visibleClues: [
          { clueId: 'night-watch-token', title: '夜巡木牌', status: 'VISIBLE' },
          { clueId: 'ledger-corner', title: '账房门角', status: 'VISIBLE' },
        ],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [
          {
            eventId: 'evt-2',
            summary: '系统已记录关键记忆：血迹木牌与账房门角形成关联。',
            occurredAt: '2026-04-11T14:25:00',
          },
        ],
      });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'SYSTEM',
          speakerType: 'SYSTEM',
          eventSummary: '夜巡开始，系统提示更夫正在等候问询。',
          createTime: '2026-04-11T14:20:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5102',
          eventType: 'MEMORY_WRITE',
          speakerType: 'SYSTEM',
          eventSummary: '关键记忆已写入：血迹木牌与账房门角形成关联。',
          createTime: '2026-04-11T14:25:00',
        },
      ]);
    mocks.getRoomOpening.mockResolvedValue({
      roomId: '7001',
      sessionId: '8001',
      scriptId: '1001',
      roomStatus: 'PLAYING',
      assignedRole: {
        roleId: '2001',
        roleName: '巡城录事',
      },
      openingNarrative: '夜巡已起，众人需在更房与账房之间理清线索。',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      visibleClues: [{ clueId: 'night-watch-token', title: '夜巡木牌', status: 'VISIBLE' }],
      npcSummaries: [{ npcRoleId: '3001', roleName: '更夫', shortIntro: '只在证据被点中时补充口供。' }],
    });
    mocks.submitSessionAction.mockResolvedValue({
      actionId: '6001',
      accepted: true,
      sessionVersion: 4,
      responseMode: 'TEXT',
      replyText: '更夫压低声音，说血迹一路延向账房门角。',
      riskLevel: 'MEDIUM',
      settlementReady: false,
      npcReplies: [
        { npcRoleId: '3001', roleName: '更夫', replyText: '账房门角确有异常。' },
      ],
      sceneAction: {
        actionType: 'ANSWER_INVESTIGATION',
        actionLabel: 'FACT_GUIDANCE',
      },
      clueUpdates: [
        { clueId: 'ledger-corner', title: '账房门角', status: 'VISIBLE' },
      ],
      memoryWrites: [
        { memoryType: 'INVESTIGATION_NOTE', summary: '血迹木牌与账房门角形成关联。' },
      ],
      stageTransition: {
        fromStageId: 'stage-opening',
        toStageId: 'stage-investigation',
        toStageName: '调查追问',
      },
    });

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    await wrapper.get('[data-testid="session-action-content"]').setValue('我追问更夫昨夜账房门角发生了什么。');
    await wrapper.get('[data-testid="submit-session-action"]').trigger('click');
    await flushPromises();

    expect(mocks.submitSessionAction).toHaveBeenCalledWith(
      '8001',
      expect.objectContaining({
        actionType: 'SPEAK',
        content: '我追问更夫昨夜账房门角发生了什么。',
        expectedStageId: 'stage-opening',
      }),
    );
    expect(wrapper.text()).toContain('更夫压低声音');
    expect(wrapper.text()).toContain('调查追问');
    expect(wrapper.text()).toContain('账房门角');
    expect(wrapper.text()).toContain('行动判定');
    expect(wrapper.text()).toContain('调查反馈');
    expect(wrapper.text()).toContain('事实导向');
    expect(wrapper.text()).toContain('调查记录');
    expect(wrapper.text()).toContain('风险等级：中');
  });

  it('shows an end dialog with the latest history record and waits for settlement confirmation when the script is finished', async () => {
    vi.useFakeTimers();
    mocks.routeState.params = { sessionId: '8007' };
    mocks.getSessionContext
      .mockResolvedValueOnce({
        sessionId: '8007',
        roomId: '7009',
        scriptId: '14',
        sessionVersion: 6,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-investigation',
        currentStageName: '账册追问',
        selfRole: { roleId: '2001', roleName: '沈砚' },
        visibleClues: [
          { clueId: 'clue-old-contract-fragment', title: '旧契残页', status: 'DISCOVERED' },
          { clueId: 'clue-third-watch-testimony', title: '三更口供', status: 'DISCOVERED' },
        ],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [],
      })
      .mockResolvedValueOnce({
        sessionId: '8007',
        roomId: '7009',
        scriptId: '14',
        sessionVersion: 7,
        sessionStatus: 'FINISHED',
        currentStageId: 'stage-confrontation',
        currentStageName: '祠灯对质',
        selfRole: { roleId: '2001', roleName: '沈砚' },
        visibleClues: [
          { clueId: 'clue-old-contract-fragment', title: '旧契残页', status: 'DISCOVERED' },
          { clueId: 'clue-third-watch-testimony', title: '三更口供', status: 'DISCOVERED' },
        ],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [
          {
            eventId: 'evt-ending',
            summary: '玩家公开旧契残页并进入祠灯对质。',
            occurredAt: '2026-04-17T14:40:00',
          },
        ],
      });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        {
          id: '5201',
          eventType: 'PLAYER_ACTION',
          speakerType: 'PLAYER',
          speakerRoleId: '2002',
          speakerDisplayName: 'Mask',
          speakerRoleName: '陆青瓷',
          eventSummary: '我还不能承认婚契残页在我手里。',
          createTime: '2026-04-17T14:35:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5202',
          eventType: 'PLAYER_ACTION',
          speakerType: 'PLAYER',
          speakerRoleId: '2001',
          speakerDisplayName: 'Jack',
          speakerRoleName: '沈砚',
          eventSummary: '我公开旧契残页和三更口供，要求祠灯对质并指认陆青瓷藏契。',
          createTime: '2026-04-17T14:40:00',
        },
      ]);
    mocks.submitSessionAction.mockResolvedValue({
      actionId: '6007',
      accepted: true,
      sessionVersion: 7,
      responseMode: 'TEXT',
      replyText: '旧契残页、三更口供与账册撕痕互相印证，藏契灭证链条成立。',
      settlementReady: true,
      npcReplies: [],
      clueUpdates: [],
      memoryWrites: [],
      stageTransition: {
        fromStageId: 'stage-investigation',
        toStageId: 'stage-confrontation',
        toStageName: '祠灯对质',
      },
    });

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    await wrapper.get('[data-testid="session-action-content"]').setValue('我公开旧契残页和三更口供，要求祠灯对质并指认陆青瓷藏契。');
    await wrapper.get('[data-testid="submit-session-action"]').trigger('click');
    await flushPromises();

    expect(wrapper.get('[data-testid="session-ended-dialog"]').text()).toContain('剧本已结束');
    expect(wrapper.get('[data-testid="session-ended-dialog"]').text()).toContain('Jack：我公开旧契残页和三更口供');
    expect(wrapper.get('[data-testid="session-ended-inline"]').text()).toContain('互动输入已关闭');
    expect(wrapper.get('[data-testid="session-ended-inline"]').text()).toContain('点击“进入结算”');

    await vi.advanceTimersByTimeAsync(3000);
    await flushPromises();

    expect(mocks.push).not.toHaveBeenCalled();

    await wrapper.get('[data-testid="session-ended-settlement"]').trigger('click');

    expect(mocks.push).toHaveBeenCalledWith('/player/sessions/8007/settlement');
  });

  it('refreshes the session automatically when the backend reports a stale stage on submit', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 3,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-opening',
        currentStageName: '夜巡导入',
        selfRole: { roleId: '2001', roleName: '巡城录事' },
        visibleClues: [],
        allowedActions: ['SPEAK', 'INSPECT'],
        recentEvents: [],
      })
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 4,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-investigation',
        currentStageName: '调查追问',
        selfRole: { roleId: '2001', roleName: '巡城录事' },
        visibleClues: [
          { clueId: 'ledger-corner', title: '账房门角', status: 'VISIBLE' },
        ],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [
          {
            eventId: 'evt-2',
            summary: '其他玩家已将剧情推进到调查追问。',
            occurredAt: '2026-04-11T14:25:00',
          },
        ],
      });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'SYSTEM',
          speakerType: 'SYSTEM',
          eventSummary: '夜巡开始。',
          createTime: '2026-04-11T14:20:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5102',
          eventType: 'STAGE_TRANSITION',
          speakerType: 'SYSTEM',
          eventSummary: '剧情已推进到调查追问。',
          createTime: '2026-04-11T14:25:00',
        },
      ]);
    mocks.submitSessionAction.mockRejectedValueOnce(new Error('当前剧情阶段已更新，请刷新后重试'));

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    await wrapper.get('[data-testid="session-action-content"]').setValue('我继续追问更夫。');
    await wrapper.get('[data-testid="submit-session-action"]').trigger('click');
    await flushPromises();

    expect(mocks.getSessionContext).toHaveBeenCalledTimes(2);
    expect(mocks.getSessionTimeline).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).toContain('调查追问');
    expect(wrapper.text()).toContain('账房门角');
    expect(wrapper.text()).toContain('已自动刷新');
  });

  it('refreshes session timeline automatically without manual reload', async () => {
    vi.useFakeTimers();
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: { roleId: '2001', roleName: '巡城录事' },
      visibleClues: [],
      allowedActions: ['SPEAK'],
      recentEvents: [],
    });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'SYSTEM',
          speakerType: 'SYSTEM',
          eventSummary: '夜巡开始。',
          createTime: '2026-04-11T14:20:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'SYSTEM',
          speakerType: 'SYSTEM',
          eventSummary: '夜巡开始。',
          createTime: '2026-04-11T14:20:00',
        },
        {
          id: '5102',
          eventType: 'NPC_REPLY',
          speakerType: 'NPC',
          eventSummary: '更夫：账房门角确有异常。',
          createTime: '2026-04-11T14:21:00',
        },
      ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).not.toContain('账房门角确有异常');

    await vi.advanceTimersByTimeAsync(1000);
    await flushPromises();

    expect(mocks.getSessionTimeline).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).toContain('更夫');
    expect(wrapper.text()).toContain('账房门角确有异常');
  });

  it('keeps loaded chat history when refresh returns only the latest timeline window', async () => {
    vi.useFakeTimers();
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: { roleId: '2001', roleName: '巡城录事' },
      visibleClues: [],
      allowedActions: ['SPEAK'],
      recentEvents: [],
    });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'PLAYER_ACTION',
          speakerType: 'PLAYER',
          speakerRoleId: '2001',
          speakerRoleName: '巡城录事',
          speakerDisplayName: 'Jack Chen',
          eventSummary: '第一轮旧记录还应保留。',
          createTime: '2026-04-11T14:20:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5112',
          eventType: 'NPC_REPLY',
          speakerType: 'NPC',
          speakerRoleName: '更夫',
          speakerDisplayName: '更夫',
          eventSummary: '第十二轮新记录进入最新窗口。',
          createTime: '2026-04-11T14:31:00',
        },
      ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).toContain('第一轮旧记录还应保留。');

    await vi.advanceTimersByTimeAsync(1000);
    await flushPromises();

    expect(mocks.getSessionTimeline).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).toContain('第一轮旧记录还应保留。');
    expect(wrapper.text()).toContain('第十二轮新记录进入最新窗口。');
  });

  it('loads older timeline pages without dropping the current latest messages', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      scriptId: '1001',
      sessionVersion: 3,
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-opening',
      currentStageName: '夜巡导入',
      selfRole: { roleId: '2001', roleName: '巡城录事' },
      visibleClues: [],
      allowedActions: ['SPEAK'],
      recentEvents: [],
    });
    mocks.getSessionTimeline
      .mockResolvedValueOnce([
        ...Array.from({ length: 9 }, (_, index) => ({
          id: `510${index + 2}`,
          eventType: 'SYSTEM',
          speakerType: 'SYSTEM',
          eventSummary: `最新窗口占位记录 ${index + 1}`,
          createTime: `2026-04-11T14:2${index}:00`,
        })),
        {
          id: '5112',
          eventType: 'NPC_REPLY',
          speakerType: 'NPC',
          speakerRoleName: '更夫',
          speakerDisplayName: '更夫',
          eventSummary: '最新窗口里的当前消息。',
          createTime: '2026-04-11T14:31:00',
        },
      ])
      .mockResolvedValueOnce([
        {
          id: '5101',
          eventType: 'PLAYER_ACTION',
          speakerType: 'PLAYER',
          speakerRoleId: '2001',
          speakerRoleName: '巡城录事',
          speakerDisplayName: 'Jack Chen',
          eventSummary: '更早页面里的旧消息。',
          createTime: '2026-04-11T14:20:00',
        },
      ]);

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).toContain('最新窗口里的当前消息。');
    await wrapper.get('[data-testid="load-older-timeline"]').trigger('click');
    await flushPromises();

    expect(mocks.getSessionTimeline).toHaveBeenNthCalledWith(2, '8001', {
      pageNum: 2,
      pageSize: 10,
    });
    expect(wrapper.text()).toContain('更早页面里的旧消息。');
    expect(wrapper.text()).toContain('最新窗口里的当前消息。');
  });

  it('renders settlement detail and clears the active room entry', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionSettlement.mockResolvedValue({
      sessionId: '8001',
      roomId: '7001',
      endingType: '真相成立',
      resultSummary: '夜巡木牌、值夜册残页与涂改登记已经形成闭环，祠堂对质完成后真相成立。',
      settledAt: '2026-04-11T14:30:00',
      campResult: [
        {
          campName: '查明真相阵营',
          result: '胜利',
          summary: '三条关键线索完成闭环，终局指认成立。',
        },
        {
          campName: '灭证保身阵营',
          result: '失败',
          summary: '谢清词未能继续掩盖涂改出入登记的事实。',
        },
      ],
      roleOutcome: [
        {
          roleId: '2001',
          roleName: '裴砚书',
          camp: '查明真相阵营',
          result: '达成',
          summary: '成功公开值夜册残页，补足关键证据链。',
        },
        {
          roleId: '2003',
          roleName: '谢清词',
          camp: '灭证保身阵营',
          result: '未达成',
          summary: '灭证链条在祠堂对质中暴露。',
        },
      ],
      playerFeedback: {
        title: '单局反馈',
        description: '请从沉浸感、线索清晰度和节奏感给出本局反馈。',
        dimensions: [
          { code: 'immersion', label: '沉浸感', hint: '角色和气氛是否成立' },
          { code: 'clue_clarity', label: '线索清晰度', hint: '关键线索是否足够好理解' },
        ],
      },
    });

    const wrapper = mountPage(SettlementPage);
    await flushPromises();

    expect(wrapper.text()).toContain('真相成立');
    expect(wrapper.text()).toContain('查明真相阵营');
    expect(wrapper.text()).toContain('灭证保身阵营');
    expect(wrapper.text()).toContain('裴砚书');
    expect(wrapper.text()).toContain('谢清词');
    expect(wrapper.text()).toContain('单局反馈');
    expect(wrapper.text()).toContain('沉浸感');
    expect(wrapper.text()).not.toContain('回看房间');
    expect(mocks.clearActivePlayerSession).toHaveBeenCalledTimes(1);

    await wrapper.get('[data-testid="feedback-score-immersion-5"]').trigger('click');
    await wrapper.get('[data-testid="feedback-score-clue_clarity-4"]').trigger('click');
    await wrapper.get('[data-testid="player-feedback-comment"]').setValue('对质阶段足够清晰，但还可以再压缩一点前置铺垫。');
    await wrapper.get('[data-testid="submit-player-feedback"]').trigger('click');

    expect(mocks.push).toHaveBeenCalledWith('/player/lobby');
  });

  it('enters room after match success on the stable player flow', async () => {
    vi.useFakeTimers();
    const matchedTicket = {
      ticketId: '9101',
      scriptId: '1004',
      matchStatus: 'MATCHED',
      waitStage: 2,
      currentCandidateId: 'candidate-1004-round-1',
      candidateRoomId: '7009',
      candidateSessionId: '8009',
      currentPlayerCount: 2,
      requiredPlayerCount: 2,
    };
    mocks.routeState.params = { scriptId: '1004' };
    mocks.getPlayerScriptDetail.mockResolvedValue({
      scriptId: '1004',
      title: '双人对决·夜巡长安',
      theme: '国风悬疑',
      worldType: '历史演义',
      playerCountMin: 2,
      playerCountMax: 2,
      expectedDurationMinutes: 60,
      matchAvailability: true,
      summary: '双人快速测试剧本',
      entryStatus: 'OPEN',
      matchingNotes: ['双人局可快速验证匹配主链路。'],
    });
    mocks.createMatchTicket.mockResolvedValue({
      ticketId: '9101',
      scriptId: '1004',
      matchStatus: 'PENDING_MATCH',
      waitStage: 1,
      currentPlayerCount: 1,
      requiredPlayerCount: 2,
    });
    mocks.getMatchTicketDetail.mockResolvedValueOnce(matchedTicket);

    const wrapper = mountPage(ScriptDetailPage);
    await flushPromises();

    await wrapper.get('[data-testid="start-match"]').trigger('click');
    await flushPromises();

    expect(mocks.createMatchTicket).toHaveBeenCalledWith(expect.not.objectContaining({
      gamePreferences: expect.any(Array),
      interestTags: expect.any(Array),
      preferredRoleTags: expect.any(Array),
      teamMode: expect.any(String),
    }));
    expect(wrapper.text()).toContain('匹配成功');
    expect(wrapper.text()).toContain('7009');
    await vi.advanceTimersByTimeAsync(1000);
    await flushPromises();
    expect(mocks.getMatchTicketDetail).toHaveBeenCalledTimes(1);
    expect(wrapper.text()).toContain('匹配成功');
    expect(wrapper.text()).toContain('7009');

    await wrapper.get('[data-testid="match-modal-primary-action"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/player/sessions/8009');
  });

  it('shows explicit queue player counts while waiting for a shared match', async () => {
    mocks.routeState.params = { scriptId: '1004' };
    mocks.getPlayerScriptDetail.mockResolvedValue({
      scriptId: '1004',
      title: '双人对决·夜巡长安',
      theme: '国风悬疑',
      worldType: '历史演义',
      playerCountMin: 2,
      playerCountMax: 2,
      expectedDurationMinutes: 60,
      matchAvailability: true,
      summary: '双人快速测试剧本',
      entryStatus: 'OPEN',
      matchingNotes: ['双人局可快速验证匹配主链路。'],
    });
    mocks.createMatchTicket.mockResolvedValue({
      ticketId: '9101',
      scriptId: '1004',
      matchStatus: 'PENDING_MATCH',
      waitStage: 1,
      currentPlayerCount: 1,
      requiredPlayerCount: 2,
    });
    mocks.getMatchTicketDetail.mockResolvedValue({
      ticketId: '9101',
      scriptId: '1004',
      matchStatus: 'PENDING_MATCH',
      waitStage: 1,
      currentPlayerCount: 1,
      requiredPlayerCount: 2,
    });

    const wrapper = mountPage(ScriptDetailPage);
    await flushPromises();

    await wrapper.get('[data-testid="start-match"]').trigger('click');
    await flushPromises();

    expect(wrapper.get('[data-testid="match-player-count"]').text()).toContain('1/2');
    expect(wrapper.text()).toContain('当前队列 1/2');
  });
});
