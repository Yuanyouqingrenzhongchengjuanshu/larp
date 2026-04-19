import fs from 'node:fs/promises';
import path from 'node:path';

import { chromium } from 'playwright';

const WEB_BASE_URL = 'http://127.0.0.1:7200';
const API_BASE_URL = 'http://127.0.0.1:7100';
const ACCESS_CACHE_KEY = 'triflow-admin-1.0.0-dev-core-access';
const TITLE = '夜巡血簿';

const mainDraft = {
  expectedDurationMinutes: '90',
  playerCountMax: '4',
  playerCountMin: '4',
  summary:
    '长安灯会前夜，账房血迹、值夜册残页与被调换的巡更口供同时出现。四名协查者必须在夜巡时限内拼出真相，并在对质前判断究竟是谁在灭证保身。',
  theme: '国风悬疑',
  title: TITLE,
  worldType: '历史演义',
};

const roles = [
  {
    goals: '核实血迹木牌来源\n确认值夜册是否被人做手脚',
    name: '裴砚书',
    privateSetting: '你知道昨夜有人调换过值夜册，但不想让同伴立刻知道你见过残页。',
    publicSetting: '新任巡夜录事，负责核对更房口供与城门巡牌。',
    speakingStyle: '克制沉稳，先陈证据后下结论',
    taboos: '不要率先暴露你提前见过值夜册残页',
    type: 'PLAYER',
  },
  {
    goals: '拼出案发前后的巡更时间线\n试探同伴是否隐瞒线索',
    name: '沈观澜',
    privateSetting: '你曾在案发前见过形迹可疑的账房杂役，但还没决定是否公开。',
    publicSetting: '资深巡城差役，熟悉夜巡路线与城门更替时辰。',
    speakingStyle: '直接利落，偏重时间线和现场细节',
    taboos: '不要轻易提起你看见过的可疑杂役',
    type: 'PLAYER',
  },
  {
    goals: '核对灯会名册中的异常访客\n避免自己改动名册的事过早曝光',
    name: '谢清词',
    privateSetting: '你私下修改过出入登记，真实目标是把自己从案发链条中摘出去。',
    publicSetting: '掌管灯会名册的文书，熟悉出入登记与内院往来。',
    speakingStyle: '温和审慎，会反复确认细节',
    taboos: '不要主动承认你碰过出入登记',
    type: 'PLAYER',
  },
  {
    goals: '确认账册缺页与血迹的关联\n判断是谁有机会重贴封签',
    name: '陆沉舟',
    privateSetting: '你发现过封签被重贴的痕迹，但担心牵出旧案。',
    publicSetting: '外调协查书吏，擅长辨认账目与封签。',
    speakingStyle: '冷静克制，善于从账目推断关系',
    taboos: '不要直接说出你怀疑的旧案关联人',
    type: 'PLAYER',
  },
  {
    goals: '提供开场口供\n补充巡更交接的时间线缺口',
    name: '更夫',
    privateSetting: '你记得有人临时换过巡更木牌，但只会在被问到时承认。',
    publicSetting: '负责报更和夜巡交接，掌握第一手口供。',
    speakingStyle: '谨慎、碎片化作答，只在证据被点中时透露关键信息',
    taboos: '不要凭空确认凶手身份',
    type: 'AI_NPC',
  },
  {
    goals: '补充人物关系\n证明谁在深夜进入过内院',
    name: '掌灯侍女',
    privateSetting: '你看见过谢清词深夜改动名册，但担心惹祸上身。',
    publicSetting: '负责灯会前掌灯与内院往来，熟悉人物关系。',
    speakingStyle: '观察细致，偏重情绪与关系变化',
    taboos: '不要越权直接确认案情结论',
    type: 'AI_NPC',
  },
  {
    goals: '验证账册封签\n说明钥匙与账房门口的见闻',
    name: '账房老仆',
    privateSetting: '你知道封签被重贴过，但只有看到账册和残页一起出现才会松口。',
    publicSetting: '长期守着账房门口，了解账册与钥匙去向。',
    speakingStyle: '慢条斯理，只答被点中的问题',
    taboos: '不要主动泄露未被问到的账目秘密',
    type: 'AI_NPC',
  },
];

const plotNodes = [
  {
    nodeId: 'node-1',
    summary:
      '长安灯会前夜，四名协查者在更房会合，更夫交出错置的夜巡木牌，众人得知账房出现血迹与异常交接。',
    type: 'OPENING',
  },
  {
    nodeId: 'node-2',
    summary:
      '玩家分头核对值夜册残页、封签账册与出入登记，掌灯侍女和账房老仆给出彼此冲突的证词。',
    type: 'INVESTIGATION',
  },
  {
    nodeId: 'node-3',
    summary:
      '祠堂对质开始，玩家公开木牌、残页和登记改动，逼谢清词解释为何篡改出入记录并灭证保身。',
    type: 'CONFRONTATION',
  },
  {
    nodeId: 'node-4',
    summary:
      '系统根据公开证据链和最终指认进入收束，输出真相成立或错判收束的阵营与角色结果。',
    type: 'ENDING',
  },
];

const branchRules = [
  '公开夜巡木牌并核对值夜册后，正式进入调查追问',
  '账册残页、封签痕迹与登记冲突形成闭环后，进入祠堂对质',
  '完成终局指认并公开站队后，进入结算收束',
  '若调查轮次耗尽且关键线索未闭环，则强制进入证据不足收束',
];

const clues = [
  {
    revealStageId: 'node-1',
    title: '夜巡木牌',
    verifyRule: '必须与巡更时间线和更房口供互相印证，才能证明班次被调换。',
    visibilityRule: '开场由更夫交出，所有玩家均可看到。',
  },
  {
    revealStageId: 'node-2',
    title: '值夜册残页',
    verifyRule: '需与重贴封签账册一起解释，才能证明账册被人为改动。',
    visibilityRule: '裴砚书公开核对木牌后，值夜册残页才能被正式查看。',
  },
  {
    revealStageId: 'node-2',
    title: '重贴封签账册',
    verifyRule: '必须由账房老仆确认封签重贴痕迹后才算有效。',
    visibilityRule: '陆沉舟检查账房封签并追问老仆后可见。',
  },
  {
    revealStageId: 'node-2',
    title: '涂改出入登记',
    verifyRule: '需与掌灯侍女口供或灯会名册冲突比对后才能成立。',
    visibilityRule: '调查灯会名册并质询谢清词后公开。',
  },
  {
    revealStageId: 'node-1',
    title: '更房口供冲突',
    verifyRule: '必须与夜巡木牌和出入登记时间核对，才能形成终局指认依据。',
    visibilityRule: '对更夫进行两轮以上交叉质询后公开。',
  },
];

async function login(username, password) {
  const response = await fetch(`${API_BASE_URL}/base/client/auth/login`, {
    body: JSON.stringify({ password, username }),
    headers: { 'Content-Type': 'application/json' },
    method: 'POST',
  });
  const payload = await response.json();
  if (!response.ok || !payload?.success || !payload?.data?.accessToken) {
    throw new Error(`login failed for ${username}: ${JSON.stringify(payload)}`);
  }
  return payload.data.accessToken;
}

async function createAuthedContext(browser, token) {
  const context = await browser.newContext();
  await context.addInitScript(
    ([cacheKey, accessToken]) => {
      localStorage.setItem(
        cacheKey,
        JSON.stringify({ accessCodes: [], accessToken }),
      );
    },
    [ACCESS_CACHE_KEY, token],
  );
  return context;
}

async function waitForResponseOk(page, predicate, action) {
  const [response] = await Promise.all([
    page.waitForResponse((candidate) => {
      try {
        return predicate(candidate);
      } catch {
        return false;
      }
    }),
    action(),
  ]);
  if (!response.ok()) {
    throw new Error(`request failed: ${response.url()} -> ${response.status()}`);
  }
  return response;
}

async function waitForPageReady(page, selector) {
  await page.waitForSelector(selector, { state: 'visible', timeout: 60_000 });
}

async function fillInput(page, selector, value) {
  const locator = page.locator(selector);
  await locator.waitFor({ state: 'visible', timeout: 60_000 });
  await locator.fill(value);
}

async function createScript(page) {
  await page.goto(`${WEB_BASE_URL}/creator/scripts/new`, { waitUntil: 'domcontentloaded' });
  await waitForPageReady(page, '[data-testid="script-title"]');

  await fillInput(page, '[data-testid="script-title"]', mainDraft.title);
  await fillInput(page, '[data-testid="script-theme"]', mainDraft.theme);
  await fillInput(page, '[data-testid="script-world-type"]', mainDraft.worldType);
  await fillInput(page, '[data-testid="player-count-min"]', mainDraft.playerCountMin);
  await fillInput(page, '[data-testid="player-count-max"]', mainDraft.playerCountMax);
  await fillInput(page, '[data-testid="expected-duration"]', mainDraft.expectedDurationMinutes);
  await fillInput(page, '[data-testid="script-summary"]', mainDraft.summary);

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes('/larp/creator/scripts')
      && response.request().method() === 'POST',
    async () => {
      await page.locator('[data-testid="create-script"]').click();
    },
  );

  await page.waitForURL(/\/creator\/script-versions\/\d+\/overview/, { timeout: 60_000 });
  const versionMatch = page.url().match(/\/creator\/script-versions\/(\d+)\/overview/);
  if (!versionMatch?.[1]) {
    throw new Error(`cannot resolve versionId from url: ${page.url()}`);
  }
  return versionMatch[1];
}

async function editRoles(page, versionId) {
  await page.goto(`${WEB_BASE_URL}/creator/script-versions/${versionId}/roles`, {
    waitUntil: 'domcontentloaded',
  });
  await waitForPageReady(page, '[data-testid="role-name-0"]');

  for (let i = 0; i < roles.length - 1; i++) {
    await page.getByRole('button', { name: '添加角色' }).click();
  }

  for (let index = 0; index < roles.length; index++) {
    const role = roles[index];
    const nameLocator = page.locator(`[data-testid="role-name-${index}"]`);
    const section = nameLocator.locator('xpath=ancestor::section[1]');
    await nameLocator.fill(role.name);
    await section.locator('select').first().selectOption(role.type);
    await fillInput(page, `[data-testid="role-public-setting-${index}"]`, role.publicSetting);
    await fillInput(page, `[data-testid="role-private-setting-${index}"]`, role.privateSetting);
    await fillInput(page, `[data-testid="role-speaking-style-${index}"]`, role.speakingStyle);
    await fillInput(page, `[data-testid="role-goals-${index}"]`, role.goals);
    await fillInput(page, `[data-testid="role-taboos-${index}"]`, role.taboos);
  }

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes(`/larp/creator/script-versions/${versionId}/roles`)
      && response.request().method() === 'PUT',
    async () => {
      await page.locator('[data-testid="save-roles"]').click();
    },
  );
}

async function selectPlotNode(page, nodeId) {
  await page.locator(`[data-testid="plot-node-card-${nodeId}"]`).click();
  await page.waitForFunction(
    (expected) => {
      const element = document.querySelector('[data-testid="active-node-id"]');
      return element?.textContent?.trim() === expected;
    },
    nodeId,
    { timeout: 10_000 },
  );
}

async function editPlot(page, versionId) {
  await page.goto(`${WEB_BASE_URL}/creator/script-versions/${versionId}/plot`, {
    waitUntil: 'domcontentloaded',
  });
  await waitForPageReady(page, '[data-testid="plot-node-card-node-1"]');

  for (let i = 0; i < plotNodes.length - 1; i++) {
    await page.getByRole('button', { name: '在下方添加节点' }).click();
  }

  for (const node of plotNodes) {
    await selectPlotNode(page, node.nodeId);
    await page.locator('label:has-text("节点类型") select').selectOption(node.type);
    await fillInput(page, '[data-testid="active-node-summary"]', node.summary);
  }

  await selectPlotNode(page, 'node-2');
  await page.locator('[data-testid="add-branch-from-active"]').click();

  const triggerInputs = page.locator('[data-testid="plot-branch-list"] input[placeholder="输入触发条件"]');
  for (let index = 0; index < branchRules.length; index++) {
    await triggerInputs.nth(index).fill(branchRules[index]);
  }

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes(`/larp/creator/script-versions/${versionId}/plot-graph`)
      && response.request().method() === 'PUT',
    async () => {
      await page.locator('[data-testid="save-plot-draft"]').click();
    },
  );
}

async function editClues(page, versionId) {
  await page.goto(`${WEB_BASE_URL}/creator/script-versions/${versionId}/clues`, {
    waitUntil: 'domcontentloaded',
  });
  await waitForPageReady(page, '[data-testid="clue-title-0"]');

  for (let i = 0; i < clues.length - 1; i++) {
    await page.getByRole('button', { name: '添加线索' }).click();
  }

  for (let index = 0; index < clues.length; index++) {
    const clue = clues[index];
    await fillInput(page, `[data-testid="clue-title-${index}"]`, clue.title);
    await fillInput(page, `[data-testid="clue-stage-${index}"]`, clue.revealStageId);
    await fillInput(page, `[data-testid="clue-visibility-${index}"]`, clue.visibilityRule);
    await fillInput(page, `[data-testid="clue-verify-rule-${index}"]`, clue.verifyRule);
  }

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes(`/larp/creator/script-versions/${versionId}/clues`)
      && response.request().method() === 'PUT',
    async () => {
      await page.locator('[data-testid="save-clues"]').click();
    },
  );
}

async function submitRelease(page, versionId) {
  await page.goto(`${WEB_BASE_URL}/creator/script-versions/${versionId}/release`, {
    waitUntil: 'domcontentloaded',
  });
  await waitForPageReady(page, '[data-testid="release-note"]');

  await fillInput(
    page,
    '[data-testid="release-note"]',
    '夜巡血簿完整样例已补齐主档、4个玩家角色、3个AI NPC、4幕剧情、5条关键线索，申请进入可匹配状态用于玩家端完整流程联调。',
  );
  await page.locator('[data-testid="enable-matching"]').selectOption('true');

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes(`/larp/creator/script-versions/${versionId}/release`)
      && response.request().method() === 'POST',
    async () => {
      await page.locator('[data-testid="submit-release"]').click();
    },
  );
}

async function approveRelease(page) {
  await page.goto(`${WEB_BASE_URL}/admin/review-queue`, { waitUntil: 'domcontentloaded' });
  await waitForPageReady(page, 'text=审核队列');

  await page.locator('input[placeholder="输入剧本标题关键字"]').fill(TITLE);
  await page.getByRole('button', { name: '刷新队列' }).click();

  const reviewCard = page.locator('article').filter({ hasText: TITLE }).first();
  await reviewCard.waitFor({ state: 'visible', timeout: 60_000 });
  await reviewCard.getByRole('button', { name: '进入审核详情' }).click();

  await waitForPageReady(page, '[data-testid="review-decision"]');
  await page.locator('[data-testid="review-decision"]').selectOption('APPROVE');
  await fillInput(
    page,
    '[data-testid="review-reason"]',
    '样例剧本已具备完整主档、角色、线索、剧情与发布说明，允许进入玩家端联调。',
  );

  await waitForResponseOk(
    page,
    (response) =>
      response.url().includes('/larp/admin/scripts/')
      && response.url().includes('/review')
      && response.request().method() === 'POST',
    async () => {
      await page.locator('[data-testid="submit-review"]').click();
    },
  );
}

async function verifyLobbyVisible(page) {
  await page.goto(`${WEB_BASE_URL}/player/lobby`, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(
    (expectedTitle) => document.body.innerText.includes(expectedTitle),
    TITLE,
    { timeout: 60_000 },
  );
}

async function main() {
  const browser = await chromium.launch({ headless: true });
  const outputDir = path.resolve('..', 'output');

  try {
    const jackToken = await login('jack', 'root');
    const adminToken = await login('admin', 'root');

    const creatorContext = await createAuthedContext(browser, jackToken);
    const creatorPage = await creatorContext.newPage();

    const versionId = await createScript(creatorPage);
    await editRoles(creatorPage, versionId);
    await editPlot(creatorPage, versionId);
    await editClues(creatorPage, versionId);
    await submitRelease(creatorPage, versionId);

    const adminContext = await createAuthedContext(browser, adminToken);
    const adminPage = await adminContext.newPage();
    await approveRelease(adminPage);

    await verifyLobbyVisible(creatorPage);

    const result = {
      approved: true,
      title: TITLE,
      verifiedInLobby: true,
      versionId,
    };
    await fs.writeFile(
      path.join(outputDir, 'night-watch-creation-result.json'),
      JSON.stringify(result, null, 2),
      'utf8',
    );
    console.log(JSON.stringify(result, null, 2));

    await adminContext.close();
    await creatorContext.close();
  } finally {
    await browser.close();
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
