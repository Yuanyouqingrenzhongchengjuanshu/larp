import { mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { performance } from 'node:perf_hooks';
import process from 'node:process';
import { fileURLToPath } from 'node:url';

import { summarizeDurationsMs } from './larp-local-demo-utils.mjs';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const WEB_ROOT = path.resolve(SCRIPT_DIR, '..');
const REPO_ROOT = path.resolve(WEB_ROOT, '..');
const AI_BASE_URL = (process.env.LARP_AI_BASE_URL || 'http://127.0.0.1:8001').replace(/\/$/, '');
const INTERNAL_TOKEN = process.env.TRIFLOW_INTERNAL_SERVICE_TOKEN || 'dev-internal-token';
const OUTPUT_DIR = process.env.LARP_OUTPUT_DIR || path.join(REPO_ROOT, 'output');
const OUTPUT_FILE = path.join(OUTPUT_DIR, 'larp-ai-response-budget-result.json');
const LATENCY_GOAL_MS = 2000;

function log(message) {
  console.log(`[larp-ai-budget] ${message}`);
}

function roundMs(value) {
  return Math.round(Number(value) * 100) / 100;
}

function normalizeErrorPayload(payload) {
  if (!payload || typeof payload !== 'object') {
    return '';
  }
  return payload.message || payload.msg || payload.error || JSON.stringify(payload);
}

async function request(pathname, body, sampleMeta) {
  const startedAt = performance.now();
  const url = `${AI_BASE_URL}${pathname}`;
  const response = await fetch(url, {
    method: 'POST',
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      'X-Internal-Service-Token': INTERNAL_TOKEN,
    },
    body: JSON.stringify(body),
  });
  const text = await response.text();
  const payload = text ? JSON.parse(text) : null;
  const durationMs = roundMs(performance.now() - startedAt);

  if (!response.ok || (payload && payload.success === false)) {
    throw new Error(`POST ${pathname} failed: ${response.status} ${normalizeErrorPayload(payload)}`);
  }
  return {
    ...sampleMeta,
    ok: true,
    durationMs,
    replyLength: String(payload?.replyText || '').length,
    sceneAction: payload?.sceneAction?.actionType || null,
    riskFlag: payload?.riskFlag || null,
    confidenceLevel: payload?.confidenceLevel || null,
  };
}

function sampleBodies() {
  const base = {
    sessionId: 'budget_session_001',
    roomId: 'budget_room_001',
    scriptId: 'night_watch_budget',
    scriptVersionId: 'night_watch_budget_v1',
    npcRoleId: 'npc_watchman',
    hardState: {
      sessionStatus: 'PLAYING',
      currentStageId: 'stage-investigation',
      currentStageName: '调查追问',
      visibleClues: [
        { clueId: 'clue-token', title: '夜巡木牌' },
        { clueId: 'clue-ledger', title: '值夜册残页' },
      ],
    },
    recentContext: [
      { speaker: 'PLAYER', text: '我们刚核对木牌，发现更次对不上。' },
    ],
    retrievalPolicy: { mode: 'DIALOGUE' },
    outputConstraint: {
      tone: '国风克制',
      npcRoleName: '更夫',
      speakingStyle: '谨慎、碎片化作答，只在证据被点中时透露关键信息',
    },
  };

  return [
    {
      sampleId: 'progress_hint',
      body: {
        ...base,
        playerAction: {
          actionType: 'SPEAK',
          text: '眼下没方向了，先查哪条线索更稳妥？',
        },
      },
    },
    {
      sampleId: 'clue_interrogation',
      body: {
        ...base,
        playerAction: {
          actionType: 'USE_CLUE',
          text: '我把夜巡木牌递给更夫，请他确认这是不是昨夜三更那一班。',
        },
      },
    },
    {
      sampleId: 'timeline_question',
      body: {
        ...base,
        playerAction: {
          actionType: 'SPEAK',
          text: '三更前后到底是谁接过木牌？你只说自己亲眼看见的。',
        },
      },
    },
  ];
}

async function main() {
  log(`AI base=${AI_BASE_URL}`);
  const samples = [];
  for (const sample of sampleBodies()) {
    const result = await request('/internal/ai/npc/respond', sample.body, {
      sampleId: sample.sampleId,
      endpoint: '/internal/ai/npc/respond',
      budgetScope: 'ai_service_complete_reply',
    });
    samples.push(result);
    log(`${sample.sampleId} durationMs=${result.durationMs}, sceneAction=${result.sceneAction}`);
  }

  const summary = summarizeDurationsMs(samples.map((sample) => sample.durationMs));
  const meetsTwoSecondGoal = summary.p95Ms !== null && summary.p95Ms <= LATENCY_GOAL_MS;
  const result = {
    status: samples.every((sample) => sample.ok) ? 'PASS' : 'FAIL',
    aiBaseUrl: AI_BASE_URL,
    latencyGoalMs: LATENCY_GOAL_MS,
    goalDefinition: '待确认：首字时间 / 完整回复 / 动作提交全链路。当前脚本只测 AI Service npc/respond 完整回复 HTTP 往返。',
    samples,
    p50Ms: summary.p50Ms,
    p95Ms: summary.p95Ms,
    summary,
    meetsTwoSecondGoal,
    notes: [
      '该结果不等同于玩家动作提交全链路耗时。',
      '若 p95 小于 2000ms，只能说明当前 AI Service 样本接口在本机环境内满足该预算。',
      '论文仍需同时引用 output/lamp-contract-action-latency-result.json 的端到端动作采样边界。',
    ],
    measuredAt: new Date().toISOString(),
  };

  await mkdir(OUTPUT_DIR, { recursive: true });
  await writeFile(OUTPUT_FILE, `${JSON.stringify(result, null, 2)}\n`, 'utf8');
  log(`wrote ${OUTPUT_FILE}`);
  log(`status=${result.status}, p50Ms=${result.p50Ms}, p95Ms=${result.p95Ms}, meetsTwoSecondGoal=${result.meetsTwoSecondGoal}`);

  if (result.status !== 'PASS') {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
