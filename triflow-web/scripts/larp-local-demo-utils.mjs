const EXPECTED_CONTEXT_STAGE_ID = 'stage-confrontation';
const EXPECTED_ENDING_TYPE = '真相成立';
const EXPECTED_TRUTH_CAMP = '查明真相阵营';
const EXPECTED_CONCEAL_CAMP = '灭证保身阵营';
const EXPECTED_CONCEAL_ROLE = '陆青瓷';
const EXPECTED_CREATOR_ENDING_NODE_ID = 'node-ending';
const EXPECTED_CREATOR_ENDING_NODE_TYPE = 'ENDING';

function roundMs(value) {
  return Math.round(Number(value) * 100) / 100;
}

function nearestRank(sortedValues, percentile) {
  if (sortedValues.length === 0) {
    return null;
  }
  const rank = Math.ceil(percentile * sortedValues.length);
  return sortedValues[Math.max(0, Math.min(sortedValues.length - 1, rank - 1))];
}

function includesText(value, text) {
  return typeof value === 'string' && value.includes(text);
}

function arrayOf(value) {
  return Array.isArray(value) ? value : [];
}

function buildCheck(id, passed, expected, actual) {
  return {
    id,
    passed: Boolean(passed),
    expected,
    actual,
  };
}

export function summarizeDurationsMs(values) {
  const durations = arrayOf(values)
    .map((value) => Number(value))
    .filter((value) => Number.isFinite(value))
    .sort((left, right) => left - right);

  if (durations.length === 0) {
    return {
      count: 0,
      minMs: null,
      maxMs: null,
      avgMs: null,
      p50Ms: null,
      p95Ms: null,
    };
  }

  const total = durations.reduce((sum, value) => sum + value, 0);
  return {
    count: durations.length,
    minMs: roundMs(durations[0]),
    maxMs: roundMs(durations[durations.length - 1]),
    avgMs: roundMs(total / durations.length),
    p50Ms: roundMs(nearestRank(durations, 0.5)),
    p95Ms: roundMs(nearestRank(durations, 0.95)),
  };
}

export function summarizeMatchDurations(durations) {
  const summary = summarizeDurationsMs(durations);
  if (summary.count === 0) {
    return {
      count: 0,
      averageMs: null,
      averageSeconds: null,
      withinThreeMinutes: false,
    };
  }
  return {
    count: summary.count,
    averageMs: summary.avgMs,
    averageSeconds: roundMs(summary.avgMs / 1000),
    withinThreeMinutes: summary.avgMs <= 180_000,
  };
}

export function validateLampContractEndingEvidence(input) {
  const context = input?.context || {};
  const settlement = input?.settlement || {};
  const timeline = arrayOf(input?.timeline);
  const creatorOverview = input?.creatorOverview || {};
  const campResult = arrayOf(settlement.campResult);
  const roleOutcome = arrayOf(settlement.roleOutcome);
  const plotNodes = arrayOf(creatorOverview.plotNodes);
  const plotBranches = arrayOf(creatorOverview.plotBranches);

  const truthCamp = campResult.find((item) => item?.campName === EXPECTED_TRUTH_CAMP);
  const concealCamp = campResult.find((item) => item?.campName === EXPECTED_CONCEAL_CAMP);
  const concealRole = roleOutcome.find((item) => item?.roleName === EXPECTED_CONCEAL_ROLE);
  const endingNode = plotNodes.find((node) => node?.nodeId === EXPECTED_CREATOR_ENDING_NODE_ID);

  const hasConfrontationTransition = timeline.some(
    (item) =>
      item?.eventType === 'STAGE_TRANSITION' &&
      includesText(item.eventSummary, EXPECTED_CONTEXT_STAGE_ID),
  );
  const hasEndingBranch = plotBranches.some(
    (branch) => branch?.toNodeId === EXPECTED_CREATOR_ENDING_NODE_ID,
  );

  const checks = [
    buildCheck(
      'runtimeStage',
      context.currentStageId === EXPECTED_CONTEXT_STAGE_ID,
      EXPECTED_CONTEXT_STAGE_ID,
      context.currentStageId ?? null,
    ),
    buildCheck(
      'settlementEndingType',
      settlement.endingType === EXPECTED_ENDING_TYPE,
      EXPECTED_ENDING_TYPE,
      settlement.endingType ?? null,
    ),
    buildCheck(
      'truthCampResult',
      truthCamp?.result === '胜利',
      `${EXPECTED_TRUTH_CAMP}:胜利`,
      truthCamp ? `${truthCamp.campName}:${truthCamp.result}` : null,
    ),
    buildCheck(
      'concealCampResult',
      concealCamp?.result === '失败',
      `${EXPECTED_CONCEAL_CAMP}:失败`,
      concealCamp ? `${concealCamp.campName}:${concealCamp.result}` : null,
    ),
    buildCheck(
      'luQingciOutcome',
      concealRole?.result === '未达成',
      `${EXPECTED_CONCEAL_ROLE}:未达成`,
      concealRole ? `${concealRole.roleName}:${concealRole.result}` : null,
    ),
    buildCheck(
      'timelineConfrontationTransition',
      hasConfrontationTransition,
      `STAGE_TRANSITION -> ${EXPECTED_CONTEXT_STAGE_ID}`,
      timeline
        .filter((item) => item?.eventType === 'STAGE_TRANSITION')
        .map((item) => item.eventSummary),
    ),
    buildCheck(
      'creatorEndingNode',
      endingNode?.nodeType === EXPECTED_CREATOR_ENDING_NODE_TYPE,
      `${EXPECTED_CREATOR_ENDING_NODE_ID}:${EXPECTED_CREATOR_ENDING_NODE_TYPE}`,
      endingNode ? `${endingNode.nodeId}:${endingNode.nodeType}` : null,
    ),
    buildCheck(
      'creatorEndingBranch',
      hasEndingBranch,
      `toNodeId=${EXPECTED_CREATOR_ENDING_NODE_ID}`,
      plotBranches.map((branch) => branch?.toNodeId).filter(Boolean),
    ),
  ];

  const passedChecks = checks.filter((check) => check.passed);
  const failedChecks = checks.filter((check) => !check.passed);

  return {
    status: failedChecks.length === 0 ? 'PASS' : 'FAIL',
    checks,
    passedChecks,
    failedChecks,
    strictRuntimeEndingReached:
      context.currentStageId === 'stage-ending' || context.currentStageId === EXPECTED_CREATOR_ENDING_NODE_ID,
    runtimeEndingBoundary:
      '本地运行时以 stage-confrontation + settlementReady/结算接口作为可演示终局；创作者剧情图包含 node-ending/ENDING，但当前会话 currentStageId 不会单独跳到 node-ending。',
  };
}
