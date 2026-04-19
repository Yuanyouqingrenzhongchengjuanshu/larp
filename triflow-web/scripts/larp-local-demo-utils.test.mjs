import test from 'node:test';
import assert from 'node:assert/strict';

import {
  summarizeMatchDurations,
  summarizeDurationsMs,
  validateLampContractEndingEvidence,
} from './larp-local-demo-utils.mjs';

test('summarizeDurationsMs returns stable p50 and p95 values', () => {
  const summary = summarizeDurationsMs([100.123, 20, 300, 40, 80]);

  assert.equal(summary.count, 5);
  assert.equal(summary.minMs, 20);
  assert.equal(summary.maxMs, 300);
  assert.equal(summary.avgMs, 108.02);
  assert.equal(summary.p50Ms, 80);
  assert.equal(summary.p95Ms, 300);
});

test('summarizeMatchDurations reports average matching budget honestly', () => {
  const empty = summarizeMatchDurations([]);
  assert.equal(empty.count, 0);
  assert.equal(empty.averageMs, null);
  assert.equal(empty.averageSeconds, null);
  assert.equal(empty.withinThreeMinutes, false);

  const withinBudget = summarizeMatchDurations([45_000, 60_000, 75_000]);
  assert.equal(withinBudget.count, 3);
  assert.equal(withinBudget.averageMs, 60_000);
  assert.equal(withinBudget.averageSeconds, 60);
  assert.equal(withinBudget.withinThreeMinutes, true);

  const overBudget = summarizeMatchDurations([170_000, 190_000]);
  assert.equal(overBudget.averageMs, 180_000);
  assert.equal(overBudget.withinThreeMinutes, true);

  const clearlyOverBudget = summarizeMatchDurations([181_000, 190_000]);
  assert.equal(clearlyOverBudget.withinThreeMinutes, false);
});

test('validateLampContractEndingEvidence passes only for playable settlement evidence', () => {
  const result = validateLampContractEndingEvidence({
    context: {
      currentStageId: 'stage-confrontation',
      currentStageName: '祠堂对质',
    },
    settlement: {
      endingType: '真相成立',
      campResult: [
        { campName: '查明真相阵营', result: '胜利' },
        { campName: '灭证保身阵营', result: '失败' },
      ],
      roleOutcome: [
        { roleName: '沈砚', result: '达成' },
        { roleName: '陆青瓷', result: '未达成' },
        { roleName: '韩知微', result: '达成' },
      ],
    },
    timeline: [
      {
        eventType: 'STAGE_TRANSITION',
        eventSummary: '剧情已从 调查追问(stage-investigation) 推进到 祠堂对质(stage-confrontation)',
      },
    ],
    creatorOverview: {
      plotNodes: [
        { nodeId: 'node-opening', nodeType: 'OPENING' },
        { nodeId: 'node-ending', nodeType: 'ENDING' },
      ],
      plotBranches: [
        { fromNodeId: 'node-confrontation', toNodeId: 'node-ending' },
      ],
    },
  });

  assert.equal(result.status, 'PASS');
  assert.equal(result.failedChecks.length, 0);
  assert.equal(result.checks.every((check) => check.passed), true);
  assert.match(result.runtimeEndingBoundary, /stage-confrontation/);
  assert.match(result.runtimeEndingBoundary, /node-ending/);
});

test('validateLampContractEndingEvidence reports missing node-ending without hiding settlement evidence', () => {
  const result = validateLampContractEndingEvidence({
    context: {
      currentStageId: 'stage-confrontation',
      currentStageName: '祠堂对质',
    },
    settlement: {
      endingType: '真相成立',
      campResult: [
        { campName: '查明真相阵营', result: '胜利' },
        { campName: '灭证保身阵营', result: '失败' },
      ],
      roleOutcome: [
        { roleName: '陆青瓷', result: '未达成' },
      ],
    },
    timeline: [],
    creatorOverview: {
      plotNodes: [{ nodeId: 'node-opening', nodeType: 'OPENING' }],
      plotBranches: [],
    },
  });

  assert.equal(result.status, 'FAIL');
  assert.ok(result.failedChecks.some((check) => check.id === 'creatorEndingNode'));
  assert.ok(result.passedChecks.some((check) => check.id === 'settlementEndingType'));
});
