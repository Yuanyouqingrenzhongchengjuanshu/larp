import { createPinia } from 'pinia';
import { flushPromises, mount } from '@vue/test-utils';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import LobbyPage from '#/views/larp/player/lobby/index.vue';
import MatchingPage from '#/views/larp/player/matching/index.vue';
import SessionPage from '#/views/larp/player/session/index.vue';
import ScriptDetailPage from '#/views/larp/player/script-detail/index.vue';

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  routeState: {
    params: {} as Record<string, string>,
  },
  getPlayerScriptPage: vi.fn(),
  getPlayerScriptDetail: vi.fn(),
  createMatchTicket: vi.fn(),
  getMatchTicketDetail: vi.fn(),
  getSessionContext: vi.fn(),
  submitSessionAction: vi.fn(),
  getSessionTimeline: vi.fn(),
}));

vi.mock('vue-router', () => ({
  useRoute: () => mocks.routeState,
  useRouter: () => ({
    push: mocks.push,
  }),
}));

vi.mock('#/api/larp', () => ({
  getPlayerScriptPage: mocks.getPlayerScriptPage,
  getPlayerScriptDetail: mocks.getPlayerScriptDetail,
  createMatchTicket: mocks.createMatchTicket,
  getMatchTicketDetail: mocks.getMatchTicketDetail,
  getSessionContext: mocks.getSessionContext,
  submitSessionAction: mocks.submitSessionAction,
  getSessionTimeline: mocks.getSessionTimeline,
}));

function mountPage(component: Parameters<typeof mount>[0]) {
  return mount(component, {
    global: {
      plugins: [createPinia()],
      stubs: {
        ElAlert: true,
        ElButton: {
          template: '<button @click="$emit(\'click\')"><slot /></button>',
        },
        ElCard: {
          template: '<section><slot /></section>',
        },
        ElCol: {
          template: '<div><slot /></div>',
        },
        ElDescriptions: {
          template: '<dl><slot /></dl>',
        },
        ElDescriptionsItem: {
          template: '<div><slot /></div>',
        },
        ElEmpty: {
          template: '<div><slot />empty</div>',
        },
        ElForm: {
          template: '<form><slot /></form>',
        },
        ElFormItem: {
          template: '<div><slot /></div>',
        },
        ElInput: {
          props: ['modelValue'],
          template:
            '<textarea :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)"></textarea>',
        },
        ElOption: true,
        ElRow: {
          template: '<div><slot /></div>',
        },
        ElSelect: {
          props: ['modelValue'],
          template:
            '<select :value="modelValue" @change="$emit(\'update:modelValue\', $event.target.value)"><slot /></select>',
        },
        ElTag: {
          template: '<span><slot /></span>',
        },
      },
    },
  });
}

describe('larp player main flow', () => {
  beforeEach(() => {
    mocks.push.mockReset();
    mocks.getPlayerScriptPage.mockReset();
    mocks.getPlayerScriptDetail.mockReset();
    mocks.createMatchTicket.mockReset();
    mocks.getMatchTicketDetail.mockReset();
    mocks.getSessionContext.mockReset();
    mocks.submitSessionAction.mockReset();
    mocks.getSessionTimeline.mockReset();
    mocks.routeState.params = {};
  });

  it('renders lobby scripts from backend page shape and exposes a visible match entry', async () => {
    mocks.getPlayerScriptPage.mockResolvedValue({
      records: [
        {
          scriptId: '1001',
          title: '可验证成功样例',
          theme: '国风悬疑',
          worldType: '历史演绎',
          playerCountMin: 4,
          playerCountMax: 4,
          expectedDurationMinutes: 90,
          matchAvailability: true,
        },
      ],
      totalRow: 1,
    });

    const wrapper = mountPage(LobbyPage);
    await flushPromises();

    expect(wrapper.text()).toContain('可验证成功样例');

    expect(wrapper.find('[data-testid="start-match-1001"]').exists()).toBe(true);

    await wrapper.get('[data-testid="start-match-1001"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/player/scripts/1001');
  });

  it('creates a match ticket from script detail and jumps to matching page', async () => {
    mocks.routeState.params = { scriptId: '1001' };
    mocks.getPlayerScriptDetail.mockResolvedValue({
      scriptId: '1001',
      title: '可验证成功样例',
      theme: '国风悬疑',
      worldType: '历史演绎',
      summary: '主链路成功流样例。',
      playerCountMin: 4,
      playerCountMax: 4,
      expectedDurationMinutes: 90,
      entryStatus: 'OPEN',
      matchingNotes: ['允许等待阶段放宽'],
    });
    mocks.createMatchTicket.mockResolvedValue({
      ticketId: '9001',
      matchStatus: 'PENDING_MATCH',
      waitStage: 1,
    });

    const wrapper = mountPage(ScriptDetailPage);
    await flushPromises();

    expect(wrapper.text()).toContain('可验证成功样例');

    await wrapper.get('[data-testid="start-match"]').trigger('click');
    expect(mocks.createMatchTicket).toHaveBeenCalled();
    expect(mocks.push).toHaveBeenCalledWith('/player/matching/9001');
  });

  it('shows matched status and room jump action on matching page', async () => {
    mocks.routeState.params = { ticketId: '9001' };
    mocks.getMatchTicketDetail.mockResolvedValue({
      ticketId: '9001',
      scriptId: '1001',
      matchStatus: 'MATCHED',
      waitStage: 2,
      candidateRoomId: '7001',
      suggestions: ['已完成成局，可进入开局页'],
    });

    const wrapper = mountPage(MatchingPage);
    await flushPromises();

    expect(wrapper.text()).toContain('MATCHED');
    expect(wrapper.text()).toContain('7001');

    await wrapper.get('[data-testid="enter-room"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/player/rooms/7001/opening');
  });

  it('loads session context and updates the room after an npc action', async () => {
    mocks.routeState.params = { sessionId: '8001' };
    mocks.getSessionContext
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 1,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-opening',
        currentStageName: '夜巡导入',
        selfRole: {
          roleId: '2001',
          roleName: '巡城录事',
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
            eventId: 'event-1',
            summary: '房间已进入开局后的首轮调查。',
            occurredAt: '2026-03-25T20:00:00',
          },
        ],
      })
      .mockResolvedValueOnce({
        sessionId: '8001',
        roomId: '7001',
        scriptId: '1001',
        sessionVersion: 2,
        sessionStatus: 'PLAYING',
        currentStageId: 'stage-investigation',
        currentStageName: '调查追问',
        selfRole: {
          roleId: '2001',
          roleName: '巡城录事',
        },
        visibleClues: [
          {
            clueId: 'night-watch-token',
            title: '夜巡木牌',
            status: 'VISIBLE',
          },
          {
            clueId: 'ledger-corner',
            title: '沾血账角',
            status: 'DISCOVERED',
          },
        ],
        allowedActions: ['SPEAK', 'INSPECT', 'USE_CLUE'],
        recentEvents: [
          {
            eventId: 'event-2',
            summary: '系统已记录关键记忆：血迹木牌与更夫口供形成关联。',
            occurredAt: '2026-03-25T20:01:00',
          },
        ],
      });
    mocks.getSessionTimeline
      .mockResolvedValueOnce({
        records: [
          {
            eventId: 'event-1',
            eventType: 'SYSTEM',
            summary: '房间已进入开局后的首轮调查。',
            occurredAt: '2026-03-25T20:00:00',
          },
        ],
        totalRow: 1,
      })
      .mockResolvedValueOnce({
        records: [
          {
            eventId: 'event-memory',
            eventType: 'MEMORY_WRITE',
            summary: '系统已记录关键记忆：血迹木牌与更夫口供形成关联。',
            occurredAt: '2026-03-25T20:01:00',
          },
        ],
        totalRow: 1,
      });
    mocks.submitSessionAction.mockResolvedValue({
      actionId: 'action-1',
      accepted: true,
      sessionVersion: 2,
      npcReplies: [
        {
          npcRoleId: '3001',
          roleName: '更夫',
          replyText: '昨夜三更后，账房方向确有血迹木牌跌落。',
        },
      ],
      sceneAction: {
        actionType: 'FOCUS_NPC',
        actionLabel: '更夫压低了声音，示意你去看账房门角。',
      },
      stageTransition: {
        fromStageId: 'stage-opening',
        toStageId: 'stage-investigation',
        toStageName: '调查追问',
      },
      clueUpdates: [
        {
          clueId: 'ledger-corner',
          title: '沾血账角',
          status: 'DISCOVERED',
        },
      ],
      memoryWrites: [
        {
          memoryType: 'CLUE_MEMORY',
          summary: '血迹木牌与更夫口供形成关联。',
        },
      ],
      settlementReady: false,
    });

    const wrapper = mountPage(SessionPage);
    await flushPromises();

    expect(wrapper.text()).toContain('夜巡导入');
    expect(wrapper.text()).toContain('巡城录事');
    expect(wrapper.text()).toContain('夜巡木牌');

    await wrapper.get('[data-testid="action-content"]').setValue('我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。');
    await wrapper.get('[data-testid="send-action"]').trigger('click');
    await flushPromises();

    expect(mocks.submitSessionAction).toHaveBeenCalledWith(
      '8001',
      expect.objectContaining({
        actionType: 'SPEAK',
        content: '我查看夜巡木牌上的血迹，并追问更夫昨夜看见了什么。',
      }),
    );
    expect(wrapper.text()).toContain('昨夜三更后，账房方向确有血迹木牌跌落。');
    expect(wrapper.text()).toContain('调查追问');
    expect(wrapper.text()).toContain('沾血账角');
    expect(wrapper.text()).toContain('关键记忆');
  });
});
