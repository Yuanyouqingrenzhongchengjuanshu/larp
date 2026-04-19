import { mkdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';
import process from 'node:process';

import { validateLampContractEndingEvidence } from './larp-local-demo-utils.mjs';

const API_BASE_URL = (process.env.LARP_API_BASE_URL || 'http://127.0.0.1:7100').replace(/\/$/, '');
const OUTPUT_DIR = process.env.LARP_OUTPUT_DIR || 'output';
const SCRIPT_RESULT_FILE = path.join(OUTPUT_DIR, 'lamp-contract-script-result.json');
const BROWSER_ACTIONS_FILE = path.join(
  OUTPUT_DIR,
  'browser-lamp-contract-player-actions',
  'player-browser-actions-summary.json',
);
const SMOKE_RESULT_FILE = path.join(OUTPUT_DIR, 'lamp-contract-player-smoke-result.json');
const OUTPUT_FILE = path.join(OUTPUT_DIR, 'lamp-contract-ending-evidence-result.json');

const PLAYER_USER = {
  username: process.env.LARP_PLAYER_ONE_USERNAME || 'jack',
  password: process.env.LARP_PLAYER_ONE_PASSWORD || 'root',
};

const CREATOR_USER = {
  username: process.env.LARP_CREATOR_USERNAME || 'jack',
  password: process.env.LARP_CREATOR_PASSWORD || 'root',
};

function log(message) {
  console.log(`[lamp-ending-evidence] ${message}`);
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
    username: user.username,
    accessToken,
  };
}

function resolveTargetIds(scriptResult, browserActions, smokeResult) {
  const scriptId = Number(process.env.LAMP_SCRIPT_ID || scriptResult?.scriptId || browserActions?.scriptId || smokeResult?.scriptId);
  const versionId = Number(process.env.LAMP_SCRIPT_VERSION_ID || scriptResult?.versionId || smokeResult?.versionId);
  const sessionId = String(process.env.LARP_SESSION_ID || browserActions?.sessionId || smokeResult?.sessionId || '');

  if (!scriptId || Number.isNaN(scriptId)) {
    throw new Error(`Unable to resolve scriptId from ${SCRIPT_RESULT_FILE}, ${BROWSER_ACTIONS_FILE}, or env`);
  }
  if (!versionId || Number.isNaN(versionId)) {
    throw new Error(`Unable to resolve versionId from ${SCRIPT_RESULT_FILE} or env`);
  }
  if (!sessionId) {
    throw new Error(`Unable to resolve sessionId from ${BROWSER_ACTIONS_FILE}, ${SMOKE_RESULT_FILE}, or env`);
  }
  return { scriptId, versionId, sessionId };
}

function pickEndingNode(creatorOverview) {
  return (creatorOverview?.plotNodes || []).find((node) => node?.nodeId === 'node-ending') || null;
}

function pickEndingBranches(creatorOverview) {
  return (creatorOverview?.plotBranches || []).filter((branch) => branch?.toNodeId === 'node-ending');
}

async function main() {
  log(`API base=${API_BASE_URL}`);
  const [scriptResult, browserActions, smokeResult] = await Promise.all([
    readJsonIfPresent(SCRIPT_RESULT_FILE),
    readJsonIfPresent(BROWSER_ACTIONS_FILE),
    readJsonIfPresent(SMOKE_RESULT_FILE),
  ]);
  const { scriptId, versionId, sessionId } = resolveTargetIds(scriptResult, browserActions, smokeResult);
  log(`scriptId=${scriptId}, versionId=${versionId}, sessionId=${sessionId}`);

  const [player, creator] = await Promise.all([login(PLAYER_USER), login(CREATOR_USER)]);
  const [context, timelinePage, settlement, creatorOverview] = await Promise.all([
    request(`/larp/player/sessions/${sessionId}/context`, {
      token: player.accessToken,
    }),
    request(`/larp/player/sessions/${sessionId}/timeline`, {
      token: player.accessToken,
      query: {
        pageNum: 1,
        pageSize: 80,
      },
    }),
    request(`/larp/player/sessions/${sessionId}/settlement`, {
      token: player.accessToken,
    }),
    request(`/larp/creator/script-versions/${versionId}/overview`, {
      token: creator.accessToken,
    }),
  ]);

  const timeline = pageRecords(timelinePage);
  const validation = validateLampContractEndingEvidence({
    context,
    settlement,
    timeline,
    creatorOverview,
  });

  const result = {
    status: validation.status,
    apiBaseUrl: API_BASE_URL,
    scriptId,
    versionId,
    sessionId,
    runtimeStage: {
      currentStageId: context.currentStageId,
      currentStageName: context.currentStageName,
      strictRuntimeEndingReached: validation.strictRuntimeEndingReached,
    },
    settlementEvidence: {
      endingType: settlement.endingType,
      resultSummary: settlement.resultSummary,
      campResult: settlement.campResult,
      roleOutcome: settlement.roleOutcome,
      playerFeedbackDimensions: settlement.playerFeedback?.dimensions || [],
    },
    timelineEvidence: {
      count: timeline.length,
      stageTransitions: timeline.filter((item) => item?.eventType === 'STAGE_TRANSITION'),
    },
    creatorGraphEvidence: {
      endingNode: pickEndingNode(creatorOverview),
      endingBranches: pickEndingBranches(creatorOverview),
      plotNodeCount: creatorOverview.plotNodeCount ?? creatorOverview.plotNodes?.length ?? null,
      plotBranchCount: creatorOverview.plotBranchCount ?? creatorOverview.plotBranches?.length ?? null,
    },
    validation,
    sourceFiles: {
      scriptResult: SCRIPT_RESULT_FILE,
      browserActions: BROWSER_ACTIONS_FILE,
      fallbackSmokeResult: SMOKE_RESULT_FILE,
    },
    verifiedAt: new Date().toISOString(),
  };

  await mkdir(OUTPUT_DIR, { recursive: true });
  await writeFile(OUTPUT_FILE, `${JSON.stringify(result, null, 2)}\n`, 'utf8');
  log(`wrote ${OUTPUT_FILE}`);
  log(`status=${result.status}, runtimeStage=${context.currentStageId}, endingType=${settlement.endingType}`);

  if (result.status !== 'PASS') {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
