import { mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import process from 'node:process';

const API_BASE_URL = (process.env.LARP_API_BASE_URL || 'http://127.0.0.1:7100').replace(/\/$/, '');
const OUTPUT_DIR = process.env.LARP_OUTPUT_DIR || 'output';
const TITLE = process.env.LAMP_CONTRACT_TITLE || '灯影旧契';
const FORCE_CREATE = process.env.LAMP_FORCE_CREATE === '1';

const USERS = {
  creator: {
    username: process.env.LARP_CREATOR_USERNAME || 'jack',
    password: process.env.LARP_CREATOR_PASSWORD || 'root',
  },
  admin: {
    username: process.env.LARP_ADMIN_USERNAME || 'admin',
    password: process.env.LARP_ADMIN_PASSWORD || 'root',
  },
};

const mainDraft = {
  title: TITLE,
  theme: '国风悬疑',
  worldType: '架空古风',
  summary:
    '春灯会闭市前夜，旧当铺掌柜暴毙，柜中一纸婚契残页不翼而飞。三名与旧契有关的人被留在灯影巷内，必须在更漏尽前拼出账册、灯牌与口供之间的矛盾，判断是谁借旧契灭证自保。',
  playerCountMin: 3,
  playerCountMax: 3,
  expectedDurationMinutes: 75,
};

const roles = [
  {
    roleId: 'player-shen-yan',
    roleName: '沈砚',
    roleType: 'PLAYER',
    publicSetting: '巡街书吏，奉命封存灯影巷旧当铺账册。',
    privateSetting: '你曾在案发前私查过当铺账册，知道旧契与十年前失踪案有关。',
    speakingStyle: '克制、审慎，习惯先记证据再追问矛盾。',
    goals: ['查清旧契去向', '证明掌柜死前曾见过第二个人'],
    taboos: ['不要过早承认你私查账册'],
  },
  {
    roleId: 'player-lu-qingci',
    roleName: '陆青瓷',
    roleType: 'PLAYER',
    publicSetting: '灯会绣坊女掌事，曾与旧当铺有货款往来。',
    privateSetting: '你藏起过旧契残页，因为旧契会牵出你的家族婚约丑闻。',
    speakingStyle: '温和却会避重就轻，遇到婚契话题会转向账目纠纷。',
    goals: ['让调查停留在账目纠纷', '避免旧契完整公开'],
    taboos: ['不要主动承认你碰过婚契残页'],
  },
  {
    roleId: 'player-han-zhiwei',
    roleName: '韩知微',
    roleType: 'PLAYER',
    publicSetting: '落第医者，常替灯影巷商户看诊。',
    privateSetting: '你看出掌柜死因不像急病，但担心自己被怀疑下药。',
    speakingStyle: '细致、带医者口吻，会从症状和物证切入。',
    goals: ['证明掌柜死因异常', '逼出藏契之人'],
    taboos: ['不要先说出你随身带过安神散'],
  },
  {
    roleId: 'npc-watchman-aqi',
    roleName: '更夫阿戚',
    roleType: 'NPC',
    publicSetting: '负责灯影巷三更报时，看见过谁离开当铺。',
    privateSetting: '你记得陆青瓷比她声称的时间更晚离开。',
    speakingStyle: '短句、谨慎，只在被问到三更、灯牌、离开时间时补充口供。',
    goals: ['验证三更时间线', '在玩家追问时提供关键口供'],
    taboos: ['不要主动说出凶手', '不要脱离三更和灯牌作答'],
  },
  {
    roleId: 'npc-shopkeeper-zhouxun',
    roleName: '小掌柜周循',
    roleType: 'NPC',
    publicSetting: '死者义子，熟悉当铺账册与旧契存放位置。',
    privateSetting: '你知道旧契残页原本夹在账册第七页。',
    speakingStyle: '紧张、守规矩，回答围绕账册、契纸、柜锁状态。',
    goals: ['验证账册第七页撕痕', '说明旧契存放位置'],
    taboos: ['不要主动定罪', '不要替玩家完成推理'],
  },
];

const nodes = [
  {
    nodeId: 'node-opening',
    nodeType: 'OPENING',
    stageOrder: 1,
    summary:
      '三名玩家被留在旧当铺，更夫交出错置灯牌，小掌柜发现账册第七页有撕痕。玩家需要公开身份，并至少追问一次灯牌或账册。',
  },
  {
    nodeId: 'node-investigation',
    nodeType: 'INVESTIGATION',
    stageOrder: 2,
    summary:
      '玩家围绕账册、旧契、死因和三更口供交叉调查。至少两条线索被公开或验证后，进入终局对质。',
  },
  {
    nodeId: 'node-confrontation',
    nodeType: 'CONFRONTATION',
    stageOrder: 3,
    summary:
      '玩家把灯牌、账册撕痕、死因异常和旧契残页放在一起对质，必须明确指认或表态。',
  },
  {
    nodeId: 'node-ending',
    nodeType: 'ENDING',
    stageOrder: 4,
    summary:
      '系统根据线索闭环与指认结果进入结算，输出查明真相阵营与灭证保身阵营结果。',
  },
];

const branches = [
  {
    branchId: 'branch-opening-investigation',
    fromNodeId: 'node-opening',
    toNodeId: 'node-investigation',
    triggerRule: '公开灯牌异常或账册第七页撕痕后进入调查，解锁更夫和小掌柜的可验证口供。',
  },
  {
    branchId: 'branch-investigation-confrontation',
    fromNodeId: 'node-investigation',
    toNodeId: 'node-confrontation',
    triggerRule: '旧契残页、三更灯牌、死因异常任意两项形成互证后进入祠灯对质。',
  },
  {
    branchId: 'branch-truth-ending',
    fromNodeId: 'node-confrontation',
    toNodeId: 'node-ending',
    triggerRule: '正确指出陆青瓷藏契并试图转移调查方向，查明真相阵营胜利。',
  },
  {
    branchId: 'branch-misjudge-ending',
    fromNodeId: 'node-confrontation',
    toNodeId: 'node-ending',
    triggerRule: '错指沈砚私查账册为主责，或未公开旧契残页，灭证保身阵营胜利。',
  },
];

const clues = [
  {
    clueId: 'clue-misplaced-lamp-token',
    title: '错置灯牌',
    revealStageId: 'node-opening',
    visibilityRule: '开场由更夫阿戚交出，所有玩家可见。',
    verifyRule: '与三更口供核对后证明离开时间被伪装。',
  },
  {
    clueId: 'clue-ledger-page-seven',
    title: '账册第七页撕痕',
    revealStageId: 'node-opening',
    visibilityRule: '小掌柜周循检查账册后可见。',
    verifyRule: '与旧契残页边缘比对后成立，证明有人取走旧契。',
  },
  {
    clueId: 'clue-old-contract-fragment',
    title: '旧契残页',
    revealStageId: 'node-investigation',
    visibilityRule: '陆青瓷被追问货款与婚契后可公开或被指出。',
    verifyRule: '与账册撕痕、灯牌时间互证，指向灭证动机。',
  },
  {
    clueId: 'clue-calming-powder',
    title: '安神散药包',
    revealStageId: 'node-investigation',
    visibilityRule: '韩知微自证或被搜身后出现。',
    verifyRule: '与死者症状比对，只能证明死因异常，不直接定罪。',
  },
  {
    clueId: 'clue-third-watch-testimony',
    title: '三更口供',
    revealStageId: 'node-investigation',
    visibilityRule: '连续追问更夫阿戚后可见。',
    verifyRule: '与错置灯牌互证，锁定离开时间。',
  },
];

function log(message) {
  console.log(`[lamp-contract] ${message}`);
}

function normalizeErrorPayload(payload) {
  if (!payload || typeof payload !== 'object') {
    return '';
  }
  return payload.message || payload.msg || payload.error || JSON.stringify(payload);
}

async function request(pathname, options = {}) {
  const url = new URL(`${API_BASE_URL}${pathname}`);
  for (const [key, value] of Object.entries(options.query || {})) {
    if (value !== undefined && value !== null && value !== '') {
      url.searchParams.set(key, String(value));
    }
  }

  const response = await fetch(url, {
    method: options.method || 'GET',
    headers: {
      Accept: 'application/json',
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  });
  const text = await response.text();
  const payload = text ? JSON.parse(text) : null;

  if (!response.ok || (payload && payload.success === false)) {
    throw new Error(
      `${options.method || 'GET'} ${url.pathname} failed: ${response.status} ${normalizeErrorPayload(payload)}`,
    );
  }
  return payload?.data ?? payload;
}

function pageRecords(page) {
  if (!page) {
    return [];
  }
  if (Array.isArray(page)) {
    return page;
  }
  return page.records || page.rows || page.list || page.data || [];
}

async function login(user) {
  const data = await request('/base/client/auth/login', {
    method: 'POST',
    body: {
      username: user.username,
      password: user.password,
    },
  });
  const accessToken = data?.accessToken || data?.token || data?.tokenInfo?.accessToken;
  if (!accessToken) {
    throw new Error(`Login succeeded for ${user.username}, but accessToken was not found`);
  }
  return {
    ...user,
    accessToken,
    userId: data.userId || data.id || data.userInfo?.id,
  };
}

async function findPublishedScript(token) {
  const page = await request('/larp/player/scripts', {
    token,
    query: {
      keyword: TITLE,
      pageNum: 1,
      pageSize: 100,
    },
  });
  return pageRecords(page).find(
    (script) =>
      script.title === TITLE &&
      script.matchAvailability !== false &&
      String(script.publishStatus || '').toUpperCase() === 'RELEASED',
  );
}

function buildEvaluationContext() {
  return {
    releaseIntent: 'submit_for_review',
    script: mainDraft,
    workspace: {
      roleDefinitions: roles,
      plotNodes: nodes,
      plotBranches: branches,
      clueDefinitions: clues,
      endingBranches: branches.filter((branch) => branch.toNodeId === 'node-ending'),
    },
  };
}

async function runPlayabilityEvaluation(token, scriptId, versionId) {
  return request('/larp/creator/ai-assist/tasks', {
    token,
    method: 'POST',
    body: {
      scriptId,
      scriptVersionId: versionId,
      versionId,
      assistType: 'PLAYABILITY_EVALUATION',
      scene: 'PLAYABILITY_EVALUATION',
      worldType: mainDraft.worldType,
      sourceText: `${mainDraft.title}\n${mainDraft.summary}`,
      instruction:
        '请按三人剧本杀可玩性评估该剧本，只输出候选评估，不要改写或覆盖创作者内容。',
      constraints: [
        '检查玩家人数、玩家角色、AI NPC、剧情节点、线索链、分支结局是否闭环',
        '指出缺口并给出可采纳建议',
        '只生成候选评估，不直接修改剧本',
      ],
      contextPayload: buildEvaluationContext(),
    },
  });
}

async function createScriptPackage(creator) {
  log('creating script main draft');
  const createResult = await request('/larp/creator/scripts', {
    token: creator.accessToken,
    method: 'POST',
    body: mainDraft,
  });
  const scriptId = createResult.scriptId;
  const versionId = createResult.initialVersionId;
  if (!scriptId || !versionId) {
    throw new Error(`Unexpected script create result: ${JSON.stringify(createResult)}`);
  }

  log(`created scriptId=${scriptId}, versionId=${versionId}`);
  await request(`/larp/creator/script-versions/${versionId}/roles`, {
    token: creator.accessToken,
    method: 'PUT',
    body: {
      versionId,
      roles,
    },
  });
  log(`saved roles=${roles.length}`);

  await request(`/larp/creator/script-versions/${versionId}/plot-graph`, {
    token: creator.accessToken,
    method: 'PUT',
    body: {
      versionId,
      nodes,
      branches,
    },
  });
  log(`saved plot nodes=${nodes.length}, branches=${branches.length}`);

  await request(`/larp/creator/script-versions/${versionId}/clues`, {
    token: creator.accessToken,
    method: 'PUT',
    body: {
      versionId,
      clues,
    },
  });
  log(`saved clues=${clues.length}`);

  const evaluation = await runPlayabilityEvaluation(creator.accessToken, scriptId, versionId);
  const structured = evaluation?.structuredPayload || {};
  log(
    `AI evaluation status=${evaluation?.status || 'UNKNOWN'}, score=${structured.score ?? 'N/A'}, grade=${structured.grade || 'N/A'}`,
  );

  const release = await request(`/larp/creator/script-versions/${versionId}/release`, {
    token: creator.accessToken,
    method: 'POST',
    body: {
      versionId,
      releaseNote: '答辩演示三人完整剧本：灯影旧契。已包含玩家角色、AI NPC、线索链、分支结局与可玩性评估。',
      enableMatching: true,
    },
  });
  log(`submitted release status=${release.releaseStatus}, reviewRequired=${release.reviewRequired}`);

  return {
    scriptId,
    versionId,
    createResult,
    evaluation,
    release,
  };
}

async function waitForReviewItem(adminToken, scriptId) {
  const deadline = Date.now() + 12_000;
  while (Date.now() < deadline) {
    const page = await request('/larp/admin/scripts/review-queue', {
      token: adminToken,
      query: {
        keyword: TITLE,
        pageNum: 1,
        pageSize: 100,
      },
    });
    const item = pageRecords(page).find(
      (record) => String(record.scriptId) === String(scriptId) || record.title === TITLE,
    );
    if (item) {
      return item;
    }
    await new Promise((resolve) => setTimeout(resolve, 800));
  }
  throw new Error(`Review queue did not contain scriptId=${scriptId}, title=${TITLE}`);
}

async function approveScript(adminToken, scriptId) {
  const item = await waitForReviewItem(adminToken, scriptId);
  log(`review queue found scriptId=${item.scriptId}, versionId=${item.versionId}, status=${item.reviewStatus}`);
  const decision = await request(`/larp/admin/scripts/${scriptId}/review-decisions`, {
    token: adminToken,
    method: 'POST',
    body: {
      decision: 'APPROVE',
      reason: '本地答辩演示数据，三人角色、AI NPC、线索链和分支结局齐备，允许进入玩家大厅匹配。',
    },
  });
  log(`approved script status=${decision.reviewStatus}`);
  return {
    item,
    decision,
  };
}

async function verifyLobby(token, scriptId) {
  const page = await request('/larp/player/scripts', {
    token,
    query: {
      keyword: TITLE,
      pageNum: 1,
      pageSize: 100,
    },
  });
  const script = pageRecords(page).find((record) => String(record.scriptId || record.id) === String(scriptId));
  if (!script) {
    throw new Error(`Published scriptId=${scriptId} was not visible in player lobby`);
  }
  log(`player lobby visible scriptId=${script.scriptId || script.id}, players=${script.playerCountMin}-${script.playerCountMax}`);
  return script;
}

async function main() {
  log(`API base=${API_BASE_URL}`);
  const creator = await login(USERS.creator);
  log(`creator login ok username=${creator.username}`);
  const admin = await login(USERS.admin);
  log(`admin login ok username=${admin.username}`);

  if (!FORCE_CREATE) {
    const existing = await findPublishedScript(creator.accessToken);
    if (existing) {
      log(`reuse existing published scriptId=${existing.scriptId || existing.id}`);
      const result = {
        mode: 'reuse_existing',
        title: TITLE,
        scriptId: existing.scriptId || existing.id,
        versionId: existing.currentVersionId,
        lobby: existing,
        verifiedAt: new Date().toISOString(),
      };
      await persistResult(result);
      return result;
    }
  }

  const created = await createScriptPackage(creator);
  const review = await approveScript(admin.accessToken, created.scriptId);
  const lobby = await verifyLobby(creator.accessToken, created.scriptId);
  const result = {
    mode: 'created_and_approved',
    title: TITLE,
    scriptId: created.scriptId,
    versionId: created.versionId,
    aiEvaluation: {
      status: created.evaluation?.status,
      previewText: created.evaluation?.previewText,
      suggestions: created.evaluation?.suggestions,
      riskNotes: created.evaluation?.riskNotes,
      operationMode: created.evaluation?.operationMode,
      structuredPayload: created.evaluation?.structuredPayload,
    },
    release: created.release,
    review,
    lobby,
    verifiedAt: new Date().toISOString(),
  };
  await persistResult(result);
  return result;
}

async function persistResult(result) {
  await mkdir(OUTPUT_DIR, { recursive: true });
  const outputFile = path.join(OUTPUT_DIR, 'lamp-contract-script-result.json');
  await writeFile(outputFile, `${JSON.stringify(result, null, 2)}\n`, 'utf8');
  log(`wrote ${outputFile}`);
}

main()
  .then((result) => {
    log(`done mode=${result.mode}, scriptId=${result.scriptId}, versionId=${result.versionId}`);
  })
  .catch((error) => {
    console.error(error);
    process.exitCode = 1;
  });
