import { mkdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { performance } from 'node:perf_hooks';
import process from 'node:process';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

import { summarizeMatchDurations } from './larp-local-demo-utils.mjs';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const WEB_ROOT = path.resolve(SCRIPT_DIR, '..');
const REPO_ROOT = path.resolve(WEB_ROOT, '..');
const API_BASE_URL = (process.env.LARP_API_BASE_URL || 'http://127.0.0.1:7100').replace(/\/$/, '');
const OUTPUT_DIR = process.env.LARP_OUTPUT_DIR || path.join(REPO_ROOT, 'output');
const OUTPUT_FILE = path.join(OUTPUT_DIR, 'night-watch-four-player-smoke-result.json');
const CREATION_RESULT_FILE = path.join(OUTPUT_DIR, 'night-watch-creation-result.json');
const TITLE = '夜巡血簿';
const PLAYER_ROLE_ID = Number(process.env.LARP_PLAYER_ROLE_ID || 3);

const ADMIN = {
  username: process.env.LARP_ADMIN_USERNAME || 'admin',
  password: process.env.LARP_ADMIN_PASSWORD || 'root',
};

const USERS = [
  {
    username: process.env.LARP_PLAYER_ONE_USERNAME || 'jack',
    password: process.env.LARP_PLAYER_ONE_PASSWORD || 'root',
    createIfMissing: false,
  },
  {
    username: process.env.LARP_PLAYER_TWO_USERNAME || 'mask',
    password: process.env.LARP_PLAYER_TWO_PASSWORD || 'root',
    createIfMissing: false,
  },
  {
    username: process.env.LARP_PLAYER_THREE_USERNAME || 'chen',
    password: process.env.LARP_PLAYER_THREE_PASSWORD || 'root',
    createIfMissing: false,
  },
  {
    username: process.env.LARP_PLAYER_FOUR_USERNAME || 'yuan',
    password: process.env.LARP_PLAYER_FOUR_PASSWORD || 'root',
    createIfMissing: true,
    nickname: 'Yuan',
    realName: 'Yuan Ming',
    phone: '13800000006',
  },
];

function log(message) {
  console.log(`[night-watch-four-player] ${message}`);
}

function normalizeErrorPayload(payload) {
  if (!payload || typeof payload !== 'object') {
    return '';
  }
  return payload.message || payload.msg || payload.error || JSON.stringify(payload);
}

function roundMs(value) {
  return Math.round(Number(value) * 100) / 100;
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
  return page.records || page.rows || page.list || page.data || page.items || [];
}

async function readJsonIfPresent(filePath) {
  try {
    return JSON.parse(await readFile(filePath, 'utf8'));
  } catch (error) {
    if (error.code === 'ENOENT') {
      return null;
    }
    throw error;
  }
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
    throw new Error(`Required user does not exist: ${user.username}`);
  }

  const id = await request('/base/admin/system/user', {
    token: adminToken,
    method: 'POST',
    body: {
      username: user.username,
      password: user.password,
      passwordSet: 1,
      nickname: user.nickname || user.username,
      realName: user.realName || user.username,
      avatar: `https://api.dicebear.com/9.x/bottts-neutral/svg?seed=${user.username}`,
      gender: 1,
      phone: user.phone,
      email: `${user.username}@triflow.com`,
      deptId: 3,
      dataScope: 'DeptAndChildren',
      status: 1,
      roleIds: [PLAYER_ROLE_ID],
      remark: '本地四人剧本杀答辩演示账号',
    },
  });
  log(`created user username=${user.username}, id=${id}, role=${PLAYER_ROLE_ID}`);
  return findUser(adminToken, user.username);
}

async function findNightWatchScriptId(token) {
  const page = await request('/larp/player/scripts', {
    token,
    query: {
      keyword: TITLE,
      pageNum: 1,
      pageSize: 20,
    },
  });
  const script = pageRecords(page).find((item) => item.title === TITLE || item.scriptTitle === TITLE);
  return Number(script?.scriptId || script?.id || 0);
}

async function runCreateNightWatchSample() {
  log(`script not found, running create-night-watch-sample.mjs from ${WEB_ROOT}`);
  await new Promise((resolve, reject) => {
    const child = spawn(process.execPath, ['scripts/create-night-watch-sample.mjs'], {
      cwd: WEB_ROOT,
      env: process.env,
      stdio: 'inherit',
    });
    child.on('error', reject);
    child.on('exit', (code) => {
      if (code === 0) {
        resolve();
        return;
      }
      reject(new Error(`create-night-watch-sample.mjs exited with code ${code}`));
    });
  });
}

async function ensureNightWatchScriptId(playerToken) {
  if (process.env.NIGHT_WATCH_SCRIPT_ID) {
    return Number(process.env.NIGHT_WATCH_SCRIPT_ID);
  }
  let scriptId = await findNightWatchScriptId(playerToken);
  if (scriptId) {
    return scriptId;
  }
  const creationResult = await readJsonIfPresent(CREATION_RESULT_FILE);
  if (creationResult?.title === TITLE) {
    log(`${CREATION_RESULT_FILE} exists but scriptId is absent; checking lobby again before recreating`);
  }
  await runCreateNightWatchSample();
  scriptId = await findNightWatchScriptId(playerToken);
  if (!scriptId) {
    throw new Error(`Unable to find released script "${TITLE}" after creation`);
  }
  return scriptId;
}

async function clearActiveSession(player) {
  await request('/larp/player/active-session', {
    token: player.accessToken,
    method: 'DELETE',
  });
}

async function createTicket(player, scriptId) {
  const ticket = await request('/larp/player/match-tickets', {
    token: player.accessToken,
    method: 'POST',
    body: {
      scriptId,
      experienceLevel: 'BEGINNER',
      allowRelaxation: true,
      timeBudgetMinutes: 90,
      teamMode: 'AUTO',
      maxWaitSeconds: 45,
      clientRequestId: `night-watch-four-${scriptId}-${player.username}-${Date.now()}`,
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
  const startedAt = performance.now();
  for (let round = 1; round <= 16; round += 1) {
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
      return {
        tickets,
        matchElapsedMs: roundMs(performance.now() - startedAt),
      };
    }
    await new Promise((resolve) => setTimeout(resolve, 900));
  }
  throw new Error(`Timed out waiting for four-player match: ${JSON.stringify([...latest.values()], null, 2)}`);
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
      roleNames: opening.roleNames || [],
      selfRole: context.selfRole?.roleName,
      currentStageId: context.currentStageId,
      currentStageName: context.currentStageName,
      npcSummaries: opening.npcSummaries || [],
      visibleClues: context.visibleClues || [],
    });
    log(`${player.username} role=${context.selfRole?.roleName}, stage=${context.currentStageId}`);
  }

  const selfRoles = new Set(state.map((item) => item.selfRole).filter(Boolean));
  if (selfRoles.size !== players.length) {
    throw new Error(`Expected unique self roles for all players, got ${JSON.stringify(state, null, 2)}`);
  }
  return state;
}

function firstNpcId(state) {
  for (const item of state) {
    const npc = item.npcSummaries.find((candidate) => candidate.npcRoleId);
    if (npc?.npcRoleId) {
      return npc.npcRoleId;
    }
  }
  return null;
}

async function submitOneAction(player, sessionId, state) {
  const context = await request(`/larp/player/sessions/${sessionId}/context`, {
    token: player.accessToken,
  });
  return request(`/larp/player/sessions/${sessionId}/actions`, {
    token: player.accessToken,
    method: 'POST',
    body: {
      actionType: 'INSPECT',
      content: '我先公开夜巡木牌，并核对值夜册残页，确认更房交接存在异常。',
      targetRoleId: firstNpcId(state),
      expectedStageId: context.currentStageId,
      clientActionId: `night-watch-four-action-${player.username}-${Date.now()}`,
    },
  });
}

async function main() {
  log(`API base=${API_BASE_URL}`);
  const admin = await login(ADMIN.username, ADMIN.password);
  for (const user of USERS) {
    await ensureDemoUser(admin.accessToken, user);
  }

  const players = [];
  for (const user of USERS) {
    const session = await login(user.username, user.password);
    players.push({
      ...user,
      ...session,
    });
    await clearActiveSession(session);
    log(`player login ok username=${user.username}`);
  }

  const scriptId = await ensureNightWatchScriptId(players[0].accessToken);
  log(`scriptId=${scriptId}`);

  const ticketByUsername = new Map();
  for (const player of players) {
    ticketByUsername.set(player.username, await createTicket(player, scriptId));
  }

  const { tickets: matchedTickets, matchElapsedMs } = await waitForMatched(players, ticketByUsername);
  const { roomId, sessionId } = assertSameRoom(matchedTickets);
  log(`matched roomId=${roomId}, sessionId=${sessionId}, elapsed=${matchElapsedMs}ms`);

  const initialState = await readOpeningAndContext(players, roomId, sessionId);
  const actionResponse = await submitOneAction(players[0], sessionId, initialState);
  const finalState = await readOpeningAndContext(players, roomId, sessionId);

  const uniqueRoleCount = new Set(initialState.map((item) => item.selfRole).filter(Boolean)).size;
  const matchingSummary = summarizeMatchDurations([matchElapsedMs]);
  const result = {
    status: uniqueRoleCount === 4 ? 'PASS' : 'FAIL',
    scriptTitle: TITLE,
    scriptId,
    playerCount: players.length,
    uniqueRoleCount,
    matchElapsedMs,
    matchedWithinThreeMinutes: matchElapsedMs <= 180_000,
    matchingSummary,
    roomId,
    sessionId,
    players: players.map((player) => ({
      username: player.username,
      userId: player.userId,
    })),
    matchedTickets,
    initialState,
    actionResponse: {
      accepted: actionResponse.accepted,
      responseMode: actionResponse.responseMode,
      replyText: actionResponse.replyText,
      stageTransition: actionResponse.stageTransition,
      clueUpdates: actionResponse.clueUpdates,
      settlementReady: actionResponse.settlementReady,
    },
    finalState,
    verifiedAt: new Date().toISOString(),
  };

  await mkdir(OUTPUT_DIR, { recursive: true });
  await writeFile(OUTPUT_FILE, `${JSON.stringify(result, null, 2)}\n`, 'utf8');
  log(`wrote ${OUTPUT_FILE}`);
  log(`status=${result.status}, uniqueRoleCount=${uniqueRoleCount}, matchedWithinThreeMinutes=${result.matchedWithinThreeMinutes}`);

  if (result.status !== 'PASS') {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
