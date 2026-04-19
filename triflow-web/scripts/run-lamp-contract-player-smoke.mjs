import { mkdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';
import process from 'node:process';

const API_BASE_URL = (process.env.LARP_API_BASE_URL || 'http://127.0.0.1:7100').replace(/\/$/, '');
const OUTPUT_DIR = process.env.LARP_OUTPUT_DIR || 'output';
const SCRIPT_RESULT_FILE = path.join(OUTPUT_DIR, 'lamp-contract-script-result.json');
const PLAYER_ROLE_ID = Number(process.env.LARP_PLAYER_ROLE_ID || 3);
const EXPECTED_NPC_NAMES = ['更夫阿戚', '小掌柜周循'];

const USERS = [
  {
    key: 'jack',
    username: process.env.LARP_PLAYER_ONE_USERNAME || 'jack',
    password: process.env.LARP_PLAYER_ONE_PASSWORD || 'root',
  },
  {
    key: 'mask',
    username: process.env.LARP_PLAYER_TWO_USERNAME || 'mask',
    password: process.env.LARP_PLAYER_TWO_PASSWORD || 'root',
  },
  {
    key: 'chen',
    username: process.env.LARP_PLAYER_THREE_USERNAME || 'chen',
    password: process.env.LARP_PLAYER_THREE_PASSWORD || 'root',
    createIfMissing: false,
  },
];

const ADMIN = {
  username: process.env.LARP_ADMIN_USERNAME || 'admin',
  password: process.env.LARP_ADMIN_PASSWORD || 'root',
};

function log(message) {
  console.log(`[lamp-player-smoke] ${message}`);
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

async function login(username, password) {
  const data = await request('/base/client/auth/login', {
    method: 'POST',
    body: {
      username,
      password,
    },
  });
  const accessToken = data?.accessToken || data?.token || data?.tokenInfo?.accessToken;
  if (!accessToken) {
    throw new Error(`Login succeeded for ${username}, but accessToken was not found`);
  }
  return {
    username,
    accessToken,
    userId: data.userId || data.id || data.userInfo?.id,
  };
}

async function loadScriptId() {
  if (process.env.LAMP_SCRIPT_ID) {
    return Number(process.env.LAMP_SCRIPT_ID);
  }
  const raw = await readFile(SCRIPT_RESULT_FILE, 'utf8');
  const result = JSON.parse(raw);
  if (!result.scriptId) {
    throw new Error(`${SCRIPT_RESULT_FILE} does not contain scriptId`);
  }
  return Number(result.scriptId);
}

async function findUser(adminToken, username) {
  const page = await request('/base/admin/system/user/page', {
    token: adminToken,
    query: {
      keyword: username,
      pageNum: 1,
      pageSize: 50,
    },
  });
  return pageRecords(page).find((user) => user.username === username);
}

async function ensureDemoUser(adminToken, user) {
  const existing = await findUser(adminToken, user.username);
  if (existing) {
    log(`reuse user username=${user.username}, id=${existing.id}`);
    return existing;
  }
  if (!user.createIfMissing) {
    throw new Error(
      `Required user does not exist: ${user.username}. Run triflow-server/sql/patches/2026-04-17-seed-chen-player-role.sql first.`,
    );
  }

  const id = await request('/base/admin/system/user', {
    token: adminToken,
    method: 'POST',
    body: {
      username: user.username,
      password: user.password,
      passwordSet: 1,
      nickname: 'Chen',
      realName: 'Chen Wen',
      avatar: `https://api.dicebear.com/9.x/bottts-neutral/svg?seed=${user.username}`,
      gender: 1,
      phone: '13800000005',
      email: `${user.username}@triflow.com`,
      deptId: 3,
      dataScope: 'DeptAndChildren',
      status: 1,
      roleIds: [PLAYER_ROLE_ID],
      remark: '本地三人剧本杀答辩演示账号',
    },
  });
  log(`created user username=${user.username}, id=${id}, role=${PLAYER_ROLE_ID}`);
  return findUser(adminToken, user.username);
}

async function createTicket(player, scriptId) {
  const ticket = await request('/larp/player/match-tickets', {
    token: player.accessToken,
    method: 'POST',
    body: {
      scriptId,
      experienceLevel: 'BEGINNER',
      allowRelaxation: true,
      timeBudgetMinutes: 75,
      teamMode: 'AUTO',
      maxWaitSeconds: 30,
      clientRequestId: `lamp-contract-${scriptId}-${player.username}-${Date.now()}`,
    },
  });
  log(`${player.username} ticket=${ticket.ticketId}, status=${ticket.matchStatus}`);
  return ticket;
}

async function pollTicket(player, ticketId) {
  return request(`/larp/player/match-tickets/${ticketId}`, {
    token: player.accessToken,
  });
}

async function waitForMatched(players, ticketByUsername) {
  const latest = new Map();
  for (let round = 1; round <= 14; round += 1) {
    for (const player of players) {
      const ticket = await pollTicket(player, ticketByUsername.get(player.username).ticketId);
      latest.set(player.username, ticket);
    }
    const snapshot = players
      .map((player) => {
        const ticket = latest.get(player.username);
        return `${player.username}:${ticket.matchStatus}:${ticket.currentPlayerCount}/${ticket.requiredPlayerCount}`;
      })
      .join(' | ');
    log(`poll ${round} -> ${snapshot}`);

    const tickets = [...latest.values()];
    if (tickets.some((ticket) => ['FAILED', 'CANCELLED'].includes(ticket.matchStatus))) {
      throw new Error(`Match failed: ${JSON.stringify(tickets, null, 2)}`);
    }
    if (tickets.length === players.length && tickets.every((ticket) => ticket.matchStatus === 'MATCHED')) {
      return tickets;
    }
    await new Promise((resolve) => setTimeout(resolve, 900));
  }
  throw new Error(`Timed out waiting for three-player match: ${JSON.stringify([...latest.values()], null, 2)}`);
}

function assertSameRoom(tickets) {
  const roomIds = new Set(tickets.map((ticket) => String(ticket.candidateRoomId || ticket.roomId)));
  const sessionIds = new Set(tickets.map((ticket) => String(ticket.candidateSessionId)));
  if (roomIds.size !== 1 || sessionIds.size !== 1) {
    throw new Error(`Matched tickets did not resolve to one room/session: ${JSON.stringify(tickets, null, 2)}`);
  }
  return {
    roomId: Number([...roomIds][0]),
    sessionId: Number([...sessionIds][0]),
  };
}

async function readOpeningAndContext(players, roomId, sessionId) {
  const state = [];
  for (const player of players) {
    const opening = await request(`/larp/player/rooms/${roomId}/opening`, {
      token: player.accessToken,
    });
    const context = await request(`/larp/player/sessions/${sessionId}/context`, {
      token: player.accessToken,
    });
    state.push({
      username: player.username,
      assignedRole: opening.assignedRole?.roleName,
      selfRole: context.selfRole?.roleName,
      currentStageId: context.currentStageId,
      currentStageName: context.currentStageName,
      allowedActions: context.allowedActions,
      npcSummaries: opening.npcSummaries,
      visibleClues: context.visibleClues,
    });
    log(`${player.username} role=${context.selfRole?.roleName}, stage=${context.currentStageId}`);
  }
  const selfRoles = new Set(state.map((item) => item.selfRole).filter(Boolean));
  if (selfRoles.size !== players.length) {
    throw new Error(`Expected unique self roles for all players, got ${JSON.stringify(state, null, 2)}`);
  }
  return state;
}

function findNpcId(state, roleName) {
  for (const item of state) {
    const npc = item.npcSummaries?.find((candidate) => candidate.roleName === roleName);
    if (npc?.npcRoleId) {
      return npc.npcRoleId;
    }
  }
  return null;
}

function listNpcNames(state) {
  return [
    ...new Set(
      state.flatMap((item) =>
        (item.npcSummaries || []).map((npc) => npc.roleName).filter((roleName) => typeof roleName === 'string'),
      ),
    ),
  ];
}

function assertExpectedNpcCatalog(state) {
  const names = listNpcNames(state);
  const missing = EXPECTED_NPC_NAMES.filter((roleName) => !names.includes(roleName));
  if (missing.length > 0) {
    throw new Error(
      `Expected script NPCs were not loaded. missing=${missing.join(', ')} available=${names.join(', ') || 'none'}`,
    );
  }
}

function requireNpcId(state, roleName) {
  const npcId = findNpcId(state, roleName);
  if (!npcId) {
    throw new Error(`Expected NPC target was not found: ${roleName}. available=${listNpcNames(state).join(', ') || 'none'}`);
  }
  return npcId;
}

function assertDynamicNpcReplies(responses) {
  const expectedNames = new Set(EXPECTED_NPC_NAMES);
  const invalidReplies = responses.flatMap((response) =>
    (response.npcReplies || [])
      .filter((reply) => !expectedNames.has(reply.roleName))
      .map((reply) => `${response.username}:${reply.roleName || 'unknown'}`),
  );
  if (invalidReplies.length > 0) {
    throw new Error(`NPC replies used fallback or unexpected roles: ${invalidReplies.join(', ')}`);
  }
}

async function submitDemoActions(players, sessionId, state) {
  const shopkeeperId = requireNpcId(state, '小掌柜周循');
  const watchmanId = requireNpcId(state, '更夫阿戚');
  const actions = [
    {
      username: players[0].username,
      actionType: 'INSPECT',
      targetRoleId: shopkeeperId,
      content: '我查看账册第七页的撕痕，并请小掌柜周循说明旧契原本夹在哪里。',
    },
    {
      username: players[1].username,
      actionType: 'SPEAK',
      targetRoleId: watchmanId,
      content: '我追问更夫阿戚：三更时谁最后离开旧当铺，灯牌为什么会错置？',
    },
    {
      username: players[2].username,
      actionType: 'USE_CLUE',
      targetRoleId: shopkeeperId,
      content: '我把安神散药包与账册撕痕放在一起，说明掌柜死因异常但不能直接定罪。',
    },
  ];
  const responses = [];
  for (const action of actions) {
    const player = players.find((candidate) => candidate.username === action.username);
    const context = await request(`/larp/player/sessions/${sessionId}/context`, {
      token: player.accessToken,
    });
    const response = await request(`/larp/player/sessions/${sessionId}/actions`, {
      token: player.accessToken,
      method: 'POST',
      body: {
        actionType: action.actionType,
        content: action.content,
        targetRoleId: action.targetRoleId,
        expectedStageId: context.currentStageId,
        clientActionId: `lamp-action-${player.username}-${Date.now()}`,
      },
    });
    responses.push({
      username: player.username,
      actionType: action.actionType,
      accepted: response.accepted,
      responseMode: response.responseMode,
      replyText: response.replyText,
      npcReplies: response.npcReplies,
      stageTransition: response.stageTransition,
      clueUpdates: response.clueUpdates,
      settlementReady: response.settlementReady,
      riskLevel: response.riskLevel,
      riskNotice: response.riskNotice,
    });
    log(
      `${player.username} action=${action.actionType}, accepted=${response.accepted}, npcReplies=${response.npcReplies?.length || 0}`,
    );
  }
  return responses;
}

async function readTimeline(player, sessionId) {
  const timeline = await request(`/larp/player/sessions/${sessionId}/timeline`, {
    token: player.accessToken,
    query: {
      pageNum: 1,
      pageSize: 80,
    },
  });
  return pageRecords(timeline);
}

async function main() {
  log(`API base=${API_BASE_URL}`);
  const scriptId = await loadScriptId();
  log(`scriptId=${scriptId}`);

  const admin = await login(ADMIN.username, ADMIN.password);
  await ensureDemoUser(admin.accessToken, USERS[2]);

  const players = [];
  for (const user of USERS) {
    const session = await login(user.username, user.password);
    players.push({
      ...user,
      ...session,
    });
    log(`player login ok username=${user.username}`);
  }

  const ticketByUsername = new Map();
  for (const player of players) {
    ticketByUsername.set(player.username, await createTicket(player, scriptId));
  }
  const matchedTickets = await waitForMatched(players, ticketByUsername);
  const { roomId, sessionId } = assertSameRoom(matchedTickets);
  log(`matched roomId=${roomId}, sessionId=${sessionId}`);

  const initialState = await readOpeningAndContext(players, roomId, sessionId);
  assertExpectedNpcCatalog(initialState);
  const actionResponses = await submitDemoActions(players, sessionId, initialState);
  assertDynamicNpcReplies(actionResponses);
  const finalState = await readOpeningAndContext(players, roomId, sessionId);
  const timeline = await readTimeline(players[0], sessionId);
  const settlement = await request(`/larp/player/sessions/${sessionId}/settlement`, {
    token: players[0].accessToken,
  });

  const result = {
    scriptId,
    roomId,
    sessionId,
    expectedNpcNames: EXPECTED_NPC_NAMES,
    players: players.map((player) => ({
      username: player.username,
      userId: player.userId,
    })),
    matchedTickets,
    initialState,
    actionResponses,
    finalState,
    timelineCount: timeline.length,
    timeline,
    settlement,
    verifiedAt: new Date().toISOString(),
  };
  await mkdir(OUTPUT_DIR, { recursive: true });
  const outputFile = path.join(OUTPUT_DIR, 'lamp-contract-player-smoke-result.json');
  await writeFile(outputFile, `${JSON.stringify(result, null, 2)}\n`, 'utf8');
  log(`wrote ${outputFile}`);
  log(`done roomId=${roomId}, sessionId=${sessionId}, timeline=${timeline.length}`);
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
