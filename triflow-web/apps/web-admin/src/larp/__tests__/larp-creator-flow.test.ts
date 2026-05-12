import { createPinia } from 'pinia';
import { flushPromises, mount } from '@vue/test-utils';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import ScriptDetailPage from '#/views/larp/creator/script-detail/index.vue';
import ScriptCreatePage from '#/views/larp/creator/script-create/index.vue';
import ScriptsPage from '#/views/larp/creator/scripts/index.vue';
import VersionAiAssistPage from '#/views/larp/creator/version-ai-assist/index.vue';
import VersionCluesPage from '#/views/larp/creator/version-clues/index.vue';
import VersionOverviewPage from '#/views/larp/creator/version-overview/index.vue';
import VersionPlotPage from '#/views/larp/creator/version-plot/index.vue';
import VersionReleasePage from '#/views/larp/creator/version-release/index.vue';
import VersionRolesPage from '#/views/larp/creator/version-roles/index.vue';
import { useLarpStore } from '#/store/larp';

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  routeState: {
    params: {} as Record<string, string>,
  },
  createCreatorVersion: vi.fn(),
  createCreatorScript: vi.fn(),
  createAiAssistTask: vi.fn(),
  getCreatorScriptDetail: vi.fn(),
  getCreatorScriptPage: vi.fn(),
  getCreatorVersionWorkspace: vi.fn(),
  saveVersionClues: vi.fn(),
  savePlotGraph: vi.fn(),
  saveVersionRoles: vi.fn(),
  submitScriptRelease: vi.fn(),
}));

vi.mock('vue-router', () => ({
  useRoute: () => mocks.routeState,
  useRouter: () => ({
    push: mocks.push,
  }),
}));

vi.mock('#/api/larp/creator', () => ({
  createCreatorVersion: mocks.createCreatorVersion,
  createCreatorScript: mocks.createCreatorScript,
  createAiAssistTask: mocks.createAiAssistTask,
  getCreatorScriptDetail: mocks.getCreatorScriptDetail,
  getCreatorScriptPage: mocks.getCreatorScriptPage,
  getCreatorVersionWorkspace: mocks.getCreatorVersionWorkspace,
  savePlotGraph: mocks.savePlotGraph,
  saveVersionClues: mocks.saveVersionClues,
  saveVersionRoles: mocks.saveVersionRoles,
  submitScriptRelease: mocks.submitScriptRelease,
}));

function mountPage(component: Parameters<typeof mount>[0], pinia: ReturnType<typeof createPinia>) {
  return mount(component, {
    global: {
      plugins: [pinia],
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
        ElEmpty: {
          template: '<div><slot />empty</div>',
        },
        ElInput: {
          props: ['modelValue'],
          template:
            '<textarea :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)"></textarea>',
        },
        ElInputNumber: {
          props: ['modelValue'],
          template:
            '<input type="number" :value="modelValue" @input="$emit(\'update:modelValue\', Number($event.target.value))">',
        },
        ElOption: true,
        ElRow: {
          template: '<div><slot /></div>',
        },
        RouterLink: {
          props: ['to'],
          template: '<a :data-to="to"><slot /></a>',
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

function createWorkspaceFixture() {
  return {
    versionId: 'version_2001',
    scriptId: 'script_1001',
    completionRate: 50,
    roleCount: 1,
    plotNodeCount: 2,
    plotBranchCount: 1,
    clueCount: 1,
    releaseStatus: 'DRAFT',
    lastSavedAt: '2026-03-27T20:30:00',
    plotNodes: [
      {
        nodeId: 'node-1',
        nodeType: 'OPENING',
        stageOrder: 1,
        summary: '夜宴开场',
      },
      {
        nodeId: 'node-2',
        nodeType: 'INVESTIGATION',
        stageOrder: 2,
        summary: '侍从失踪',
      },
    ],
    plotBranches: [
      {
        branchId: 'branch-1',
        fromNodeId: 'node-1',
        toNodeId: 'node-2',
        triggerRule: '公开追问后进入调查',
      },
    ],
    roleDefinitions: [
      {
        roleId: 'role-1',
        roleName: '沈昭',
        roleType: 'PLAYER',
        publicSetting: '表面是礼部侍郎，实则暗查旧案。',
        privateSetting: '不能暴露家族旧事。',
        speakingStyle: '克制沉稳',
        goals: ['查清账册来源'],
        taboos: ['不可公开站队'],
      },
    ],
    clueDefinitions: [
      {
        clueId: 'clue-1',
        title: '染血木牌',
        revealStageId: 'node-1',
        visibilityRule: '第一幕公开搜查后可见',
        verifyRule: '与账册残页对照后生效',
      },
    ],
  };
}

describe('larp creator main flow', () => {
  beforeEach(() => {
    mocks.push.mockReset();
    mocks.createCreatorVersion.mockReset();
    mocks.createCreatorScript.mockReset();
    mocks.createAiAssistTask.mockReset();
    mocks.getCreatorScriptDetail.mockReset();
    mocks.getCreatorScriptPage.mockReset();
    mocks.getCreatorVersionWorkspace.mockReset();
    mocks.saveVersionClues.mockReset();
    mocks.savePlotGraph.mockReset();
    mocks.saveVersionRoles.mockReset();
    mocks.submitScriptRelease.mockReset();
    mocks.routeState.params = {};
  });

  it.each([
    ['overview', VersionOverviewPage],
    ['roles', VersionRolesPage],
    ['plot', VersionPlotPage],
    ['clues', VersionCluesPage],
    ['release', VersionReleasePage],
  ])('renders the fixed creator workbench navigation on the %s page', async (activeKey, component) => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue(createWorkspaceFixture());

    const wrapper = mountPage(component, pinia);
    await flushPromises();

    const nav = wrapper.get('[data-testid="creator-workbench-nav"]');
    expect(nav.text()).toContain('版本总览');
    expect(nav.text()).toContain('角色设定');
    expect(nav.text()).toContain('剧情编排');
    expect(nav.text()).toContain('线索定义');
    expect(nav.text()).toContain('发布申请');
    expect(
      wrapper.get(`[data-testid="creator-workbench-item-${activeKey}"]`).attributes('data-current'),
    ).toBe('true');
  });

  it('saves creator roles draft from the roles page', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.saveVersionRoles.mockResolvedValue(true);

    const wrapper = mountPage(VersionRolesPage, pinia);
    await wrapper.get('[data-testid="role-name-0"]').setValue('沈昭');
    await wrapper.get('[data-testid="role-public-setting-0"]').setValue('表面是礼部侍郎，实则暗查旧案。');
    await wrapper.get('[data-testid="role-private-setting-0"]').setValue('不能暴露家族旧事。');
    await wrapper.get('[data-testid="save-roles"]').trigger('click');
    await flushPromises();

    expect(mocks.saveVersionRoles).toHaveBeenCalledWith(
      'version_2001',
      expect.objectContaining({
        versionId: 'version_2001',
        roles: expect.arrayContaining([
          expect.objectContaining({
            roleName: '沈昭',
            roleType: 'PLAYER',
            privateSetting: '不能暴露家族旧事。',
          }),
        ]),
      }),
    );
    expect(wrapper.text()).toContain('已保存');
  });

  it('hydrates role definitions from persisted workspace data when the page reloads', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 0,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [
        {
          roleId: 'role-1',
          roleName: '沈昭',
          roleType: 'PLAYER',
          publicSetting: '表面是礼部侍郎，实则暗查旧案。',
          privateSetting: '不能暴露家族旧事。',
          speakingStyle: '克制沉稳',
          goals: ['查清账册来源'],
          taboos: ['不可公开站队'],
        },
      ],
      clueDefinitions: [],
    });

    const wrapper = mountPage(VersionRolesPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorVersionWorkspace).toHaveBeenCalledWith('version_2001');
    expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('沈昭');
    expect((wrapper.get('[data-testid="role-public-setting-0"]').element as HTMLTextAreaElement).value).toContain('暗查旧案');
    expect((wrapper.get('[data-testid="role-private-setting-0"]').element as HTMLTextAreaElement).value).toContain('家族旧事');
    expect(wrapper.text()).toContain('角色设定页');
  });

  it('adds roles from the bottom action and removes role drafts in place', async () => {
    const confirmSpy = vi.spyOn(window, 'confirm');
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 2,
      plotNodeCount: 0,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [
        {
          roleId: 'role-1',
          roleName: '沈昭',
          roleType: 'PLAYER',
          publicSetting: '表面是礼部侍郎，实则暗查旧案。',
          privateSetting: '不能暴露家族旧事。',
          speakingStyle: '克制沉稳',
          goals: ['查清账册来源'],
          taboos: ['不可公开站队'],
        },
        {
          roleId: 'role-2',
          roleName: '更夫',
          roleType: 'AI_NPC',
          publicSetting: '负责更房交接与第一轮口供。',
          privateSetting: '知道夜巡木牌曾被调换。',
          speakingStyle: '古雅含蓄',
          goals: ['回答巡牌来源'],
          taboos: ['不可直接说出幕后主使'],
        },
      ],
      clueDefinitions: [],
    });

    const wrapper = mountPage(VersionRolesPage, pinia);
    await flushPromises();

    try {
      expect(wrapper.html().indexOf('data-testid="add-role"')).toBeGreaterThan(
        wrapper.html().indexOf('data-testid="role-public-setting-1"'),
      );
      expect(wrapper.html().indexOf('data-testid="add-ai-role"')).toBeGreaterThan(
        wrapper.html().indexOf('data-testid="role-public-setting-1"'),
      );

      confirmSpy.mockReturnValueOnce(false);
      await wrapper.get('[data-testid="delete-role-0"]').trigger('click');
      await flushPromises();

      expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('沈昭');
      expect(wrapper.find('[data-testid="role-name-1"]').exists()).toBe(true);

      confirmSpy.mockReturnValueOnce(true);
      await wrapper.get('[data-testid="delete-role-0"]').trigger('click');
      await flushPromises();

      expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('更夫');
      expect(wrapper.find('[data-testid="role-name-1"]').exists()).toBe(false);

      confirmSpy.mockReturnValueOnce(true);
      await wrapper.get('[data-testid="delete-role-0"]').trigger('click');
      await flushPromises();

      expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('');
      expect(wrapper.find('[data-testid="role-name-1"]').exists()).toBe(false);

      await wrapper.get('[data-testid="add-role"]').trigger('click');
      await flushPromises();

      expect(wrapper.find('[data-testid="role-name-1"]').exists()).toBe(true);
      expect((wrapper.get('[data-testid="role-name-1"]').element as HTMLInputElement).value).toBe('');
      let roleTypeSelects = wrapper.findAll('select');
      expect((roleTypeSelects[1].element as HTMLSelectElement).value).toBe('PLAYER');

      await wrapper.get('[data-testid="add-ai-role"]').trigger('click');
      await flushPromises();

      expect(wrapper.find('[data-testid="role-name-2"]').exists()).toBe(true);
      roleTypeSelects = wrapper.findAll('select');
      expect((roleTypeSelects[2].element as HTMLSelectElement).value).toBe('AI_NPC');
    } finally {
      confirmSpy.mockRestore();
    }
  });

  it('shows a dedicated ai npc overview on the roles page', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 2,
      plotNodeCount: 0,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [
        {
          roleId: 'role-1',
          roleName: '沈昭',
          roleType: 'PLAYER',
          publicSetting: '表面是礼部侍郎，实则暗查旧案。',
          privateSetting: '不能暴露家族旧事。',
          speakingStyle: '克制沉稳',
          goals: ['查清账册来源'],
          taboos: ['不可公开站队'],
        },
        {
          roleId: 'role-2',
          roleName: '更夫',
          roleType: 'AI_NPC',
          publicSetting: '负责更房交接与第一轮口供。',
          privateSetting: '知道夜巡木牌曾被调换。',
          speakingStyle: '古雅含蓄',
          goals: ['回答巡牌来源', '提示账房门角异常'],
          taboos: ['不可直接说出幕后主使'],
        },
      ],
      clueDefinitions: [],
    });

    const wrapper = mountPage(VersionRolesPage, pinia);
    await flushPromises();

    expect(wrapper.text()).toContain('AI NPC 出场说明');
    expect(wrapper.text()).toContain('更夫');
    expect(wrapper.text()).toContain('负责更房交接与第一轮口供');
    expect(wrapper.text()).toContain('回答巡牌来源');
    expect(wrapper.text()).toContain('提示账房门角异常');
  });

  it('generates ai role candidates on the roles page and only applies them after explicit adoption', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 0,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [
        {
          roleId: 'role-1',
          roleName: '',
          roleType: 'PLAYER',
          publicSetting: '',
          privateSetting: '',
          speakingStyle: '',
          goals: [],
          taboos: [],
        },
      ],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_role_3001',
      assistType: 'REWRITE_SETTING',
      structuredPayload: {
        roleName: '裴相',
        roleType: 'AI_NPC',
        publicSetting: '表面主持礼制清议，实则借旧案操盘朝局。',
        privateSetting: '暗中持有能颠覆先帝遗诏的秘卷。',
        speakingStyle: '古雅含锋',
        goals: ['借祭典清洗异己', '逼出旧案知情人'],
        taboos: ['不可提前暴露秘卷', '不可公开与外戚同盟'],
      },
      suggestions: [
        '角色名称：旧候选角色',
        '公开设定：旧公开设定',
        '私有设定：旧私设',
        '说话风格：旧说话风格',
        '角色目标：旧目标',
        '禁忌边界：旧禁忌',
      ],
      riskNotes: ['建议补充与核心案件的直接关系。'],
    });

    const wrapper = mountPage(VersionRolesPage, pinia);
    await flushPromises();

    expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('');
    await wrapper.get('[data-testid="role-ai-assist-0"]').trigger('click');
    expect(wrapper.find('[data-testid="role-ai-inline-panel-0"]').exists()).toBe(true);
    expect(wrapper.html().indexOf('data-testid="role-ai-inline-panel-0"')).toBeLessThan(
      wrapper.html().indexOf('data-testid="role-public-setting-0"'),
    );
    await wrapper.get('[data-testid="role-ai-instruction"]').setValue('我想要一个表面忠诚、实际有私心的权臣角色。');
    await wrapper.get('[data-testid="generate-role-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        scriptId: 'script_1001',
        scriptVersionId: 'version_2001',
        assistType: 'REWRITE_SETTING',
        scene: 'ROLE_EDITOR',
      }),
    );
    expect(wrapper.text()).toContain('裴相');
    expect(wrapper.text()).toContain('建议补充与核心案件的直接关系。');
    expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('');

    await wrapper.get('[data-testid="adopt-role-ai-candidate-0"]').trigger('click');
    await flushPromises();

    expect((wrapper.get('[data-testid="role-name-0"]').element as HTMLInputElement).value).toBe('裴相');
    expect((wrapper.get('[data-testid="role-public-setting-0"]').element as HTMLTextAreaElement).value).toContain('操盘朝局');
    expect((wrapper.get('[data-testid="role-private-setting-0"]').element as HTMLTextAreaElement).value).toContain('秘卷');
    expect((wrapper.get('[data-testid="role-goals-0"]').element as HTMLTextAreaElement).value).toContain('借祭典清洗异己');
    expect((wrapper.get('[data-testid="role-taboos-0"]').element as HTMLTextAreaElement).value).toContain('不可提前暴露秘卷');
    expect(wrapper.text()).toContain('AI 候选已写入当前角色草稿');
  });

  it('collapses ai role goal character arrays before displaying and adopting a candidate', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      stages: [],
      plotNodes: [],
      branches: [],
      roleDefinitions: [
        {
          roleId: '',
          roleName: '',
          roleType: 'PLAYER',
          publicSetting: '',
          privateSetting: '',
          speakingStyle: '',
          goals: [],
          taboos: [],
        },
      ],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_role_3002',
      assistType: 'REWRITE_SETTING',
      structuredPayload: {
        roleName: '沈砚之',
        roleType: 'PLAYER',
        publicSetting: '沈家远房侄孙，文弱书生。',
        privateSetting: '真实身份与旧案有关。',
        speakingStyle: '克制沉稳',
        goals: Array.from('1. 暗中调查父亲当年真相。'),
        taboos: Array.from('不可提前公开真实身份。'),
      },
      suggestions: [],
      riskNotes: [],
    });

    const wrapper = mountPage(VersionRolesPage, pinia);
    await flushPromises();
    await wrapper.get('[data-testid="role-ai-assist-0"]').trigger('click');
    await wrapper.get('[data-testid="role-ai-instruction"]').setValue('生成沈家后人的玩家角色。');
    await wrapper.get('[data-testid="generate-role-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(wrapper.text()).toContain('1. 暗中调查父亲当年真相。');
    expect(wrapper.text()).not.toContain('1 . 暗 中 调 查');

    await wrapper.get('[data-testid="adopt-role-ai-candidate-0"]').trigger('click');
    await flushPromises();

    const goalsValue = (wrapper.get('[data-testid="role-goals-0"]').element as HTMLTextAreaElement).value;
    const taboosValue = (wrapper.get('[data-testid="role-taboos-0"]').element as HTMLTextAreaElement).value;
    expect(goalsValue).toBe('1. 暗中调查父亲当年真相。');
    expect(taboosValue).toBe('不可提前公开真实身份。');
  });

  it('saves clue definitions from the clues page', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.saveVersionClues.mockResolvedValue(true);

    const wrapper = mountPage(VersionCluesPage, pinia);
    await wrapper.get('[data-testid="clue-title-0"]').setValue('染血木牌');
    await wrapper.get('[data-testid="clue-stage-0"]').setValue('node-1');
    await wrapper.get('[data-testid="clue-visibility-0"]').setValue('第一幕公开搜查后可见');
    await wrapper.get('[data-testid="save-clues"]').trigger('click');
    await flushPromises();

    expect(mocks.saveVersionClues).toHaveBeenCalledWith(
      'version_2001',
      expect.objectContaining({
        versionId: 'version_2001',
        clues: expect.arrayContaining([
          expect.objectContaining({
            title: '染血木牌',
            revealStageId: 'node-1',
          }),
        ]),
      }),
    );
    expect(wrapper.text()).toContain('已保存');
  });

  it('hydrates clue definitions from persisted workspace data when the page reloads', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 50,
      roleCount: 1,
      plotNodeCount: 2,
      plotBranchCount: 1,
      clueCount: 1,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:30:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [],
      clueDefinitions: [
        {
          clueId: 'clue-1',
          title: '染血木牌',
          revealStageId: 'node-1',
          visibilityRule: '第一幕公开搜查后可见',
          verifyRule: '与账册残页对照后生效',
        },
      ],
    });

    const wrapper = mountPage(VersionCluesPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorVersionWorkspace).toHaveBeenCalledWith('version_2001');
    expect((wrapper.get('[data-testid="clue-title-0"]').element as HTMLInputElement).value).toBe('染血木牌');
    expect((wrapper.get('[data-testid="clue-stage-0"]').element as HTMLInputElement).value).toBe('node-1');
    expect((wrapper.get('[data-testid="clue-visibility-0"]').element as HTMLTextAreaElement).value).toContain('公开搜查');
  });

  it('submits release request from the release page', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue(createWorkspaceFixture());
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.submitScriptRelease.mockResolvedValue({
      versionId: 'version_2001',
      releaseStatus: 'PENDING_REVIEW',
      reviewRequired: true,
    });

    const wrapper = mountPage(VersionReleasePage, pinia);
    await flushPromises();
    await wrapper.get('[data-testid="release-note"]').setValue('完成主链路演示稿，可提交审核。');
    await wrapper.get('[data-testid="enable-matching"]').setValue('true');
    await wrapper.get('[data-testid="submit-release"]').trigger('click');
    await flushPromises();

    expect(mocks.submitScriptRelease).toHaveBeenCalledWith(
      'version_2001',
      expect.objectContaining({
        versionId: 'version_2001',
        releaseNote: '完成主链路演示稿，可提交审核。',
        enableMatching: true,
      }),
    );
    expect(wrapper.text()).toContain('PENDING_REVIEW');
  });

  it('runs playability evaluation from the release page without submitting automatically', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue(createWorkspaceFixture());
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_playability_3001',
      assistType: 'PLAYABILITY_EVALUATION',
      operationMode: 'evaluate_only',
      structuredPayload: {
        score: 68,
        grade: 'NEEDS_FIX',
        missingSections: ['缺少终局分支'],
        recommendedNextActions: ['补齐对质到结算的分支规则'],
        checks: [
          {
            id: 'plot_end',
            label: '结束条件',
            status: 'WARN',
            detail: '存在剧情节点，但终局触发仍偏弱。',
            fixSuggestion: '补齐对质到结算的分支规则。',
          },
        ],
      },
      suggestions: ['可玩性评分：68/100', '优先补齐：缺少终局分支'],
      riskNotes: ['建议发布前补齐终局触发。'],
      riskFlag: 'MEDIUM',
      confidenceLevel: 'HIGH',
    });

    const wrapper = mountPage(VersionReleasePage, pinia);
    await flushPromises();

    await wrapper.get('[data-testid="evaluate-playability"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        scriptId: 'script_1001',
        scriptVersionId: 'version_2001',
        assistType: 'PLAYABILITY_EVALUATION',
        scene: 'PLAYABILITY_EVALUATION',
        contextPayload: expect.objectContaining({
          workspace: expect.objectContaining({
            versionId: 'version_2001',
          }),
        }),
      }),
    );
    expect(mocks.submitScriptRelease).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('AI 可玩性评估');
    expect(wrapper.text()).toContain('68/100');
    expect(wrapper.text()).toContain('缺少终局分支');

    await wrapper.get('[data-testid="adjust-plot-after-evaluation"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2001/plot');
  });

  it('blocks playability evaluation when release context cannot be loaded', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockRejectedValue(new Error('版本上下文加载失败'));

    const wrapper = mountPage(VersionReleasePage, pinia);
    await flushPromises();

    const evaluateButton = wrapper.get('[data-testid="evaluate-playability"]');
    expect((evaluateButton.element as HTMLButtonElement).disabled).toBe(true);
    expect(wrapper.text()).toContain('版本上下文加载失败');

    await evaluateButton.trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).not.toHaveBeenCalled();
  });

  it('renders creator scripts page with fetched scripts and opens the selected script', async () => {
    const pinia = createPinia();
    mocks.getCreatorScriptPage.mockResolvedValue({
      items: [
        {
          scriptId: 'script_1001',
          title: '锦衣夜宴',
          theme: '宫廷疑案',
          worldType: '架空古风',
          status: 'DRAFT',
          latestVersionId: 'version_2001',
          updatedAt: '2026-03-27T20:00:00',
        },
        {
          scriptId: 'script_1002',
          title: '山雨戏灯',
          theme: '江湖悬案',
          worldType: '架空国风',
          status: 'DRAFT',
          latestVersionId: 'version_2002',
          updatedAt: '2026-03-27T19:30:00',
        },
      ],
      total: 2,
    });

    const wrapper = mountPage(ScriptsPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorScriptPage).toHaveBeenCalledWith(
      expect.objectContaining({
        pageNum: 1,
        pageSize: 10,
      }),
    );
    expect(wrapper.text()).toContain('锦衣夜宴');
    expect(wrapper.text()).toContain('山雨戏灯');
    expect(wrapper.text()).toContain('2');
    expect(wrapper.text()).toContain('继续最近草稿');
    expect(wrapper.text()).toContain('进入工作台');

    await wrapper.get('[data-testid="open-workbench-script_1001"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2001/overview');

    await wrapper.get('[data-testid="open-script-script_1001"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/creator/scripts/script_1001');
  });

  it('computes draft summary across all scripts and reveals later pages on demand', async () => {
    const pinia = createPinia();
    const firstPageItems = Array.from({ length: 10 }, (_, index) => ({
      scriptId: `script_${index + 1}`,
      title: `剧本 ${index + 1}`,
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'PUBLISHED',
      latestVersionId: `version_${index + 1}`,
      updatedAt: `2026-03-${String(27 - index).padStart(2, '0')}T20:00:00`,
    }));
    const secondPageItems = [
      {
        scriptId: 'script_11',
        title: '旧梦簪花',
        theme: '闺阁谜案',
        worldType: '架空古风',
        status: 'DRAFT',
        latestVersionId: 'version_11',
        updatedAt: '2026-03-18T20:00:00',
      },
      {
        scriptId: 'script_12',
        title: '春灯残局',
        theme: '江湖悬案',
        worldType: '架空国风',
        status: 'DRAFT',
        latestVersionId: 'version_12',
        updatedAt: '2026-03-19T20:00:00',
      },
    ];
    mocks.getCreatorScriptPage.mockImplementation(async (params?: { pageNum?: number; pageSize?: number }) => {
      if (params?.pageNum === 1) {
        return {
          items: firstPageItems,
          total: 12,
        };
      }
      if (params?.pageNum === 2) {
        return {
          items: secondPageItems,
          total: 12,
        };
      }
      return {
        items: [],
        total: 12,
      };
    });

    const wrapper = mountPage(ScriptsPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorScriptPage).toHaveBeenCalledWith(
      expect.objectContaining({
        pageNum: 1,
        pageSize: 10,
      }),
    );
    expect(wrapper.text()).toContain('草稿数');
    expect(wrapper.text()).toContain('2');
    expect(wrapper.text()).toContain('最近草稿：春灯残局');
    expect(wrapper.find('[data-testid="open-workbench-script_12"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="continue-latest-draft"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="load-more-scripts"]').exists()).toBe(true);

    await wrapper.get('[data-testid="continue-latest-draft"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_12/overview');

    await wrapper.get('[data-testid="load-more-scripts"]').trigger('click');
    await flushPromises();

    expect(mocks.getCreatorScriptPage).toHaveBeenCalledWith(
      expect.objectContaining({
        pageNum: 2,
        pageSize: 10,
      }),
    );
    expect(wrapper.text()).toContain('春灯残局');
    expect(wrapper.find('[data-testid="open-workbench-script_12"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="load-more-scripts"]').exists()).toBe(false);
  });

  it('renders version overview as the main creator hub with basic info and advanced management entry', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue(createWorkspaceFixture());
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [
        {
          versionId: 'version_2001',
          versionNo: 'v1',
          releaseStatus: 'DRAFT',
          updatedAt: '2026-03-27T20:00:00',
        },
      ],
    });

    const wrapper = mountPage(VersionOverviewPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorVersionWorkspace).toHaveBeenCalledWith('version_2001');
    expect(mocks.getCreatorScriptDetail).toHaveBeenCalledWith('script_1001');
    expect(wrapper.text()).toContain('剧本基础信息');
    expect(wrapper.text()).toContain('锦衣夜宴');
    expect(wrapper.text()).toContain('宫廷疑案');
    expect(wrapper.text()).toContain('快捷入口');
    expect(wrapper.text()).toContain('角色设定');
    expect(wrapper.text()).toContain('剧情编排');
    expect(wrapper.text()).not.toContain('AI 辅助');
    expect(wrapper.text()).toContain('版本历史与高级管理');
    expect(wrapper.get('[data-testid="open-script-advanced"]').attributes('data-to')).toBe('/creator/scripts/script_1001');
  });

  it('blocks creation and shows required field prompts when the creator leaves mandatory fields empty', async () => {
    const pinia = createPinia();

    const wrapper = mountPage(ScriptCreatePage, pinia);
    await wrapper.get('[data-testid="create-script"]').trigger('click');
    await flushPromises();

    expect(mocks.createCreatorScript).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('请填写剧本标题');
    expect(wrapper.text()).toContain('请填写题材标签');
    expect(wrapper.text()).toContain('请填写世界观');
  });

  it('renders script detail page and creates a new version into the workspace', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { scriptId: 'script_1001' };
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [
        {
          versionId: 'version_2001',
          versionNo: 'v1',
          releaseStatus: 'DRAFT',
          updatedAt: '2026-03-27T20:00:00',
        },
      ],
    });
    mocks.createCreatorVersion.mockResolvedValue('version_2002');

    const wrapper = mountPage(ScriptDetailPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorScriptDetail).toHaveBeenCalledWith('script_1001');
    expect(wrapper.text()).toContain('锦衣夜宴');
    expect(wrapper.text()).toContain('宫廷疑案');
    expect(wrapper.text()).toContain('v1');
    expect(wrapper.text()).toContain('版本历史与高级管理');

    await wrapper.get('[data-testid="continue-current-draft"]').trigger('click');
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2001/overview');

    await wrapper.get('[data-testid="create-version"]').trigger('click');
    await flushPromises();

    expect(mocks.createCreatorVersion).toHaveBeenCalledWith('script_1001', {});
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2002/overview');
  });

  it('shows ai guidance on the script create page and adopts a candidate into the local creation draft', async () => {
    const pinia = createPinia();
    const larpStore = useLarpStore(pinia);
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_script_3001',
      assistType: 'REWRITE_SETTING',
      structuredPayload: {
        title: '长夜宫谋',
        theme: '宫廷权谋',
        worldType: '架空古风',
        summary: '围绕礼制、权欲与旧案展开多方试探。',
        playerCountMin: 4,
        playerCountMax: 6,
        expectedDurationMinutes: 150,
      },
      suggestions: [
        '标题建议：旧候选标题',
        '题材建议：旧候选题材',
        '世界观建议：旧候选世界观',
        '摘要建议：旧候选摘要。',
      ],
      riskNotes: ['建议补充玩家人数与时长边界。'],
    });

    const wrapper = mountPage(ScriptCreatePage, pinia);
    await flushPromises();

    await wrapper.get('[data-testid="script-create-ai-assist"]').trigger('click');
    expect(wrapper.find('[data-testid="script-create-ai-inline-panel"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="script-create-ai-header-anchor"] [data-testid="script-create-ai-inline-panel"]').exists()).toBe(true);
    await wrapper.get('[data-testid="script-create-ai-instruction"]').setValue('我想把这个剧本改得更偏宫廷权谋。');
    await wrapper.get('[data-testid="generate-script-create-ai-candidate"]').trigger('click');
    await flushPromises();

    const aiRequest = mocks.createAiAssistTask.mock.calls[0]?.[0];
    expect(aiRequest).toEqual(expect.objectContaining({
      scene: 'SCRIPT_CREATE',
    }));
    expect(aiRequest).not.toHaveProperty('scriptId');
    expect(aiRequest).not.toHaveProperty('scriptVersionId');
    expect(wrapper.text()).toContain('长夜宫谋');
    expect((wrapper.get('[data-testid="script-title"]').element as HTMLInputElement).value).toBe('');

    await wrapper.get('[data-testid="adopt-script-create-ai-candidate-0"]').trigger('click');
    await flushPromises();

    expect(larpStore.creatorScriptDraft.title).toBe('长夜宫谋');
    expect(larpStore.creatorScriptDraft.theme).toBe('宫廷权谋');
    expect(larpStore.creatorScriptDraft.worldType).toBe('架空古风');
    expect(larpStore.creatorScriptDraft.summary).toContain('礼制');
    expect(larpStore.creatorScriptDraft.playerCountMin).toBe(4);
    expect(larpStore.creatorScriptDraft.playerCountMax).toBe(6);
    expect(larpStore.creatorScriptDraft.expectedDurationMinutes).toBe(150);
    expect((wrapper.get('[data-testid="script-title"]').element as HTMLInputElement).value).toBe('长夜宫谋');
    expect((wrapper.get('[data-testid="script-theme"]').element as HTMLInputElement).value).toBe('宫廷权谋');
    expect((wrapper.get('[data-testid="script-world-type"]').element as HTMLInputElement).value).toBe('架空古风');
    expect((wrapper.get('[data-testid="script-summary"]').element as HTMLTextAreaElement).value).toContain('礼制');
    expect((wrapper.get('[data-testid="player-count-min"]').element as HTMLInputElement).value).toBe('4');
    expect((wrapper.get('[data-testid="player-count-max"]').element as HTMLInputElement).value).toBe('6');
    expect((wrapper.get('[data-testid="expected-duration"]').element as HTMLInputElement).value).toBe('150');
    expect(wrapper.text()).toContain('AI 候选已写入当前主档草稿，尚未自动创建剧本');
    expect(mocks.createCreatorScript).not.toHaveBeenCalled();
  });

  it('creates a script and keeps the standalone ai assist page as a retired redirect only', async () => {
    const pinia = createPinia();
    mocks.createCreatorScript.mockResolvedValue({
      scriptId: 'script_1001',
      initialVersionId: 'version_2001',
      status: 'DRAFT',
    });

    const createWrapper = mountPage(ScriptCreatePage, pinia);
    await createWrapper.get('[data-testid="script-title"]').setValue('锦衣夜宴');
    await createWrapper.get('[data-testid="script-theme"]').setValue('宫廷疑案');
    await createWrapper.get('[data-testid="script-world-type"]').setValue('架空古风');
    await createWrapper.get('[data-testid="script-summary"]').setValue('一场夜宴中，众人被迫在礼法与私欲之间抉择。');
    await createWrapper.get('[data-testid="player-count-min"]').setValue('4');
    await createWrapper.get('[data-testid="player-count-max"]').setValue('6');
    await createWrapper.get('[data-testid="expected-duration"]').setValue('120');
    await createWrapper.get('[data-testid="create-script"]').trigger('click');
    await flushPromises();

    expect(mocks.createCreatorScript).toHaveBeenCalledWith(
      expect.objectContaining({
        title: '锦衣夜宴',
        theme: '宫廷疑案',
        worldType: '架空古风',
        expectedDurationMinutes: 120,
      }),
    );
    expect(mocks.push).toHaveBeenCalledWith('/creator/script-versions/version_2001/overview');

    mocks.routeState.params = { versionId: 'version_2001' };
    const aiWrapper = mountPage(VersionAiAssistPage, pinia);
    await flushPromises();

    expect(aiWrapper.text()).toContain('该页面不再承担剧情写入动作');
    expect(aiWrapper.text()).toContain('该页面已经从创作主流程中封存');
    expect(aiWrapper.find('[data-testid="apply-ai-draft"]').exists()).toBe(false);
    expect(aiWrapper.find('[data-testid="ai-instruction"]').exists()).toBe(false);
    expect(aiWrapper.find('[data-testid="generate-ai-draft"]').exists()).toBe(false);
    expect(mocks.createAiAssistTask).not.toHaveBeenCalled();

    await aiWrapper.get('[data-testid="go-to-plot-inline-ai"]').trigger('click');
    expect(mocks.push).toHaveBeenLastCalledWith('/creator/script-versions/version_2001/plot');
  });

  it('generates plot candidates on the plot page and adopts them into the current draft only after confirmation', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 1,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '',
        },
      ],
      plotBranches: [],
      roleDefinitions: [],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_plot_3001',
      assistType: 'REWRITE_SETTING',
      suggestions: [
        '节点建议：夜宴对坐，众人各怀心思。',
        '节点类型：OPENING',
        '节点建议：账册残页现身，内廷旧案被重新提起。',
        '节点类型：INVESTIGATION',
        '分支建议：完成账册比对后进入第二幕调查。',
      ],
      riskNotes: ['建议补充第二幕与线索节点的对应关系。'],
    });

    const wrapper = mountPage(VersionPlotPage, pinia);
    await flushPromises();

    expect(wrapper.find('[data-testid="plot-node-card-node-2"]').exists()).toBe(false);
    await wrapper.get('[data-testid="plot-ai-assist"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-instruction"]').setValue('我想补一个从夜宴到旧案调查的过渡。');
    await wrapper.get('[data-testid="generate-plot-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        scriptId: 'script_1001',
        scriptVersionId: 'version_2001',
        scene: 'PLOT_EDITOR',
        contextPayload: expect.objectContaining({
          operationMode: 'append',
          nodes: expect.arrayContaining([
            expect.objectContaining({
              nodeId: 'node-1',
              nodeType: 'OPENING',
              stageOrder: 1,
            }),
          ]),
          branches: [],
        }),
      }),
    );
    expect(wrapper.text()).toContain('开场');
    expect(wrapper.text()).toContain('调查');
    expect(wrapper.text()).toContain('账册残页现身');
    expect(wrapper.find('[data-testid="plot-node-card-node-2"]').exists()).toBe(false);

    await wrapper.get('[data-testid="adopt-plot-ai-candidate-0"]').trigger('click');
    await flushPromises();

    expect(wrapper.find('[data-testid="plot-node-card-node-2"]').exists()).toBe(true);
    expect(wrapper.text()).toContain('账册残页现身');
    expect(wrapper.text()).toContain('AI 候选已插入当前剧情草稿');
  });

  it('rewrites the selected plot node when ai returns rewrite_selected operation mode', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 2,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '夜宴开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '侍从失踪',
        },
      ],
      plotBranches: [],
      roleDefinitions: [],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_plot_3002',
      assistType: 'REWRITE_SETTING',
      operationMode: 'rewrite_selected',
      suggestions: [
        '节点建议：侍从当庭改口，矛盾提前爆发。',
        '节点类型：CONFRONTATION',
      ],
      riskNotes: ['当前为 rewrite_selected 模式，请确认目标节点。'],
    });

    const wrapper = mountPage(VersionPlotPage, pinia);
    await flushPromises();

    await wrapper.get('[data-testid="plot-node-card-node-2"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-assist"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-operation-mode"]').setValue('rewrite_selected');
    await wrapper.get('[data-testid="plot-ai-instruction"]').setValue('把第二幕改成更强冲突的版本。');
    await wrapper.get('[data-testid="generate-plot-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        contextPayload: expect.objectContaining({
          operationMode: 'rewrite_selected',
          targetNodeId: 'node-2',
        }),
      }),
    );
    expect(wrapper.text()).toContain('采纳方式：改写当前节点');

    await wrapper.get('[data-testid="adopt-plot-ai-candidate-0"]').trigger('click');
    await flushPromises();

    expect(wrapper.get('[data-testid="plot-node-card-node-2"]').text()).toContain('侍从当庭改口');
    expect((wrapper.get('[data-testid="active-node-summary"]').element as HTMLTextAreaElement).value).toContain('侍从当庭改口');
    expect(wrapper.text()).toContain('AI 候选已改写当前节点草稿');
  });

  it('requires selecting a downstream branch for insert_after on branching nodes and remembers the last selected mode', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 3,
      plotBranchCount: 2,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '夜宴开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '追查账册',
        },
        {
          nodeId: 'node-3',
          nodeType: 'TWIST',
          stageOrder: 3,
          summary: '偏院密谈',
        },
      ],
      plotBranches: [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
          triggerRule: '主线进入账册调查',
        },
        {
          branchId: 'branch-2',
          fromNodeId: 'node-1',
          toNodeId: 'node-3',
          triggerRule: '支线进入偏院密谈',
        },
      ],
      roleDefinitions: [],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_plot_3003',
      assistType: 'REWRITE_SETTING',
      operationMode: 'insert_after',
      suggestions: [
        '节点建议：账册残页先行曝光。',
        '节点类型：INVESTIGATION',
      ],
      riskNotes: ['请确认要顺延哪一条分支。'],
    });

    const wrapper = mountPage(VersionPlotPage, pinia);
    await flushPromises();

    await wrapper.get('[data-testid="plot-node-card-node-1"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-assist"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-operation-mode"]').setValue('insert_after');
    expect(wrapper.find('[data-testid="plot-ai-insert-target"]').exists()).toBe(true);
    await wrapper.get('[data-testid="plot-ai-instruction"]').setValue('在主线前插入一个过渡调查节点。');
    await wrapper.get('[data-testid="generate-plot-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('请选择要顺延的后继分支');

    await wrapper.get('[data-testid="plot-ai-insert-target"]').setValue('node-2');
    await wrapper.get('[data-testid="generate-plot-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        contextPayload: expect.objectContaining({
          operationMode: 'insert_after',
          insertAfterToNodeId: 'node-2',
        }),
      }),
    );

    await wrapper.get('[data-testid="close-plot-ai-panel"]').trigger('click');
    await wrapper.get('[data-testid="plot-ai-assist"]').trigger('click');
    expect((wrapper.get('[data-testid="plot-ai-operation-mode"]').element as HTMLSelectElement).value).toBe('insert_after');
  });

  it('generates clue candidates on the clues page and adopts them into the current draft only after confirmation', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 25,
      roleCount: 1,
      plotNodeCount: 1,
      plotBranchCount: 0,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:20:00',
      plotNodes: [],
      plotBranches: [],
      roleDefinitions: [],
      clueDefinitions: [],
    });
    mocks.getCreatorScriptDetail.mockResolvedValue({
      scriptId: 'script_1001',
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      status: 'DRAFT',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
      currentEditableVersionId: 'version_2001',
      versions: [],
    });
    mocks.createAiAssistTask.mockResolvedValue({
      taskId: 'task_clue_3001',
      assistType: 'REWRITE_SETTING',
      structuredPayload: {
        title: '染血腰牌',
        revealStageId: 'node-2',
        visibilityRule: '第二幕公开搜查后可见',
        verifyRule: '与账册残页对照后确认归属',
      },
      suggestions: [
        '线索标题：旧线索标题',
        '揭示阶段：node-9',
        '可见性规则：旧可见性规则',
        '验证规则：旧验证规则',
      ],
      riskNotes: ['建议补充该线索与持有人身份的因果关系。'],
    });

    const wrapper = mountPage(VersionCluesPage, pinia);
    await flushPromises();

    expect((wrapper.get('[data-testid="clue-title-0"]').element as HTMLInputElement).value).toBe('');
    await wrapper.get('[data-testid="clue-ai-assist-0"]').trigger('click');
    expect(wrapper.find('[data-testid="clue-ai-inline-panel-0"]').exists()).toBe(true);
    expect(wrapper.html().indexOf('data-testid="clue-ai-inline-panel-0"')).toBeLessThan(
      wrapper.html().indexOf('data-testid="clue-title-0"'),
    );
    await wrapper.get('[data-testid="clue-ai-instruction"]').setValue('我需要一个能把旧案和当下夜宴联系起来的关键线索。');
    await wrapper.get('[data-testid="generate-clue-ai-candidate"]').trigger('click');
    await flushPromises();

    expect(mocks.createAiAssistTask).toHaveBeenCalledWith(
      expect.objectContaining({
        scriptId: 'script_1001',
        scriptVersionId: 'version_2001',
        scene: 'CLUE_EDITOR',
      }),
    );
    expect(wrapper.text()).toContain('染血腰牌');
    expect((wrapper.get('[data-testid="clue-title-0"]').element as HTMLInputElement).value).toBe('');

    await wrapper.get('[data-testid="adopt-clue-ai-candidate-0"]').trigger('click');
    await flushPromises();

    expect((wrapper.get('[data-testid="clue-title-0"]').element as HTMLInputElement).value).toBe('染血腰牌');
    expect((wrapper.get('[data-testid="clue-stage-0"]').element as HTMLInputElement).value).toBe('node-2');
    expect((wrapper.get('[data-testid="clue-visibility-0"]').element as HTMLTextAreaElement).value).toContain('公开搜查');
    expect((wrapper.get('[data-testid="clue-verify-rule-0"]').element as HTMLTextAreaElement).value).toContain('账册残页');
    expect(wrapper.text()).toContain('AI 候选已写入当前线索草稿');
  });

  it('renders the retired ai assist page as a pure redirect notice after route navigation', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };

    const wrapper = mountPage(VersionAiAssistPage, pinia);
    await flushPromises();

    expect(wrapper.text()).toContain('该页面不再是创作主链路');
    expect(wrapper.text()).toContain('该页面已经从创作主流程中封存');
    expect(wrapper.text()).toContain('建议优先在主档、角色、剧情、线索页面内使用 AI 工具');
    expect(wrapper.text()).toContain('该页面不再承担剧情写入动作');
    expect(wrapper.find('[data-testid="apply-ai-draft"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="ai-instruction"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="generate-ai-draft"]').exists()).toBe(false);
    expect(wrapper.get('[data-testid="go-to-plot-inline-ai"]').text()).toContain('前往剧情编排页');
    expect(mocks.getCreatorVersionWorkspace).not.toHaveBeenCalled();
    expect(mocks.getCreatorScriptDetail).not.toHaveBeenCalled();
    expect(mocks.createAiAssistTask).not.toHaveBeenCalled();
  });

  it('does not invoke creator ai service from the retired ai assist page', async () => {
    const pinia = createPinia();
    const larpStore = useLarpStore(pinia);
    mocks.routeState.params = { versionId: 'version_2001' };
    larpStore.updateCurrentContext({
      scriptId: 'script_1001',
      versionId: 'version_2001',
    });
    larpStore.setCreatorScriptDraft({
      title: '锦衣夜宴',
      theme: '宫廷疑案',
      worldType: '架空古风',
      summary: '一场夜宴中，众人被迫在礼法与私欲之间抉择。',
    });

    const wrapper = mountPage(VersionAiAssistPage, pinia);
    await flushPromises();

    expect(wrapper.find('[data-testid="ai-instruction"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="generate-ai-draft"]').exists()).toBe(false);
    expect(mocks.createAiAssistTask).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('前往剧情编排页');
  });

  it('renders a plot canvas, switches the active node, and adds a branch from the selected node', async () => {
    const pinia = createPinia();
    const larpStore = useLarpStore(pinia);
    mocks.routeState.params = { versionId: 'version_2001' };
    larpStore.setCreatorPlotDraft({
      versionId: 'version_2001',
      nodes: [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '夜宴开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '侍从失踪',
        },
        {
          nodeId: 'node-3',
          nodeType: 'CONFRONTATION',
          stageOrder: 3,
          summary: '祠堂对质',
        },
      ],
      branches: [],
      lastSavedMessage: '',
    });

    const wrapper = mountPage(VersionPlotPage, pinia);
    await flushPromises();

    expect(wrapper.get('[data-testid="plot-canvas"]').text()).toContain('夜宴开场');
    await wrapper.get('[data-testid="plot-node-card-node-2"]').trigger('click');
    expect(wrapper.get('[data-testid="active-node-id"]').text()).toContain('node-2');
    expect(
      (wrapper.get('[data-testid="active-node-summary"]').element as HTMLTextAreaElement).value,
    ).toBe('侍从失踪');

    await wrapper.get('[data-testid="add-branch-from-active"]').trigger('click');
    expect(wrapper.get('[data-testid="plot-branch-list"]').text()).toContain('node-2 → node-3');
  });

  it('hydrates the plot canvas from persisted workspace data when the local draft is empty', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 50,
      roleCount: 0,
      plotNodeCount: 2,
      plotBranchCount: 1,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:30:00',
      plotNodes: [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '夜宴开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'BRANCH',
          stageOrder: 2,
          summary: '侍从失踪',
        },
      ],
      plotBranches: [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
          triggerRule: '公开追问后进入调查',
        },
      ],
    });

    const wrapper = mountPage(VersionPlotPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorVersionWorkspace).toHaveBeenCalledWith('version_2001');
    expect(wrapper.get('[data-testid="plot-canvas"]').text()).toContain('夜宴开场');
    expect(wrapper.get('[data-testid="plot-canvas"]').text()).toContain('第 2 幕 / 调查');
    expect(wrapper.get('[data-testid="plot-canvas"]').text()).not.toContain('第 2 幕 / BRANCH');
    expect(wrapper.get('[data-testid="plot-branch-list"]').text()).toContain('node-1 → node-2');
  });

  it('renders workspace verification data after plot draft is saved', async () => {
    const pinia = createPinia();
    mocks.routeState.params = { versionId: 'version_2001' };
    mocks.getCreatorVersionWorkspace.mockResolvedValue({
      versionId: 'version_2001',
      scriptId: 'script_1001',
      completionRate: 50,
      roleCount: 0,
      plotNodeCount: 3,
      plotBranchCount: 2,
      clueCount: 0,
      releaseStatus: 'DRAFT',
      lastSavedAt: '2026-03-27T20:30:00',
    });

    const wrapper = mountPage(VersionOverviewPage, pinia);
    await flushPromises();

    expect(mocks.getCreatorVersionWorkspace).toHaveBeenCalledWith('version_2001');
    expect(wrapper.text()).toContain('50%');
    expect(wrapper.text()).toContain('剧情节点');
    expect(wrapper.text()).toContain('3');
    expect(wrapper.text()).toContain('主干分支');
    expect(wrapper.text()).toContain('2');
    expect(wrapper.text()).toContain('DRAFT');
    expect(wrapper.text()).toContain('2026-03-27T20:30:00');
    expect(wrapper.text()).not.toContain('AI 辅助');
  });
});
