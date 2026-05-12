import { describe, expect, it } from 'vitest';

import {
  addBranchDraft,
  addBranchFromNode,
  appendNode,
  ensureActiveNodeId,
  mergeAiCandidate,
  moveNode,
  removeNode,
} from './plot-editor';

describe('plot-editor', () => {
  it('adds a node after the current tail and keeps stage order contiguous', () => {
    const result = appendNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
      ],
      [],
    );

    expect(result.nodes.map((item) => item.stageOrder)).toEqual([1, 2]);
    expect(result.nodes.at(-1)?.nodeId).toBe('node-2');
    expect(result.nodes.at(-1)?.nodeType).toBe('INVESTIGATION');
    expect(result.branches).toHaveLength(1);
    expect(result.branches[0]).toMatchObject({
      fromNodeId: 'node-1',
      toNodeId: 'node-2',
    });
  });

  it('removes a node together with related branches and reorders the remaining nodes', () => {
    const result = removeNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '调查',
        },
        {
          nodeId: 'node-3',
          nodeType: 'ENDING',
          stageOrder: 3,
          summary: '结局',
        },
      ],
      [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
          triggerRule: '进入调查',
        },
        {
          branchId: 'branch-2',
          fromNodeId: 'node-2',
          toNodeId: 'node-3',
          triggerRule: '进入结局',
        },
      ],
      'node-2',
    );

    expect(result.nodes.map((item) => item.nodeId)).toEqual(['node-1', 'node-3']);
    expect(result.nodes.map((item) => item.stageOrder)).toEqual([1, 2]);
    expect(result.branches).toEqual([]);
  });

  it('moves a node up and keeps branch data intact for explicit editing', () => {
    const result = moveNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '调查',
        },
        {
          nodeId: 'node-3',
          nodeType: 'ENDING',
          stageOrder: 3,
          summary: '结局',
        },
      ],
      [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-3',
          triggerRule: '隐藏线索公开',
        },
      ],
      'node-3',
      'up',
    );

    expect(result.nodes.map((item) => item.nodeId)).toEqual(['node-1', 'node-3', 'node-2']);
    expect(result.nodes.map((item) => item.stageOrder)).toEqual([1, 2, 3]);
    expect(result.branches[0]).toMatchObject({
      fromNodeId: 'node-1',
      toNodeId: 'node-3',
      triggerRule: '隐藏线索公开',
    });
  });

  it('adds an explicit editable branch draft between nodes', () => {
    const result = addBranchDraft(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '调查',
        },
      ],
      [],
    );

    expect(result).toHaveLength(1);
    expect(result[0]).toMatchObject({
      fromNodeId: 'node-1',
      toNodeId: 'node-2',
    });
  });

  it('adds a branch from the active node to the next stage node without duplicating existing links', () => {
    const result = addBranchFromNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '调查',
        },
        {
          nodeId: 'node-3',
          nodeType: 'ENDING',
          stageOrder: 3,
          summary: '结局',
        },
      ],
      [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
          triggerRule: '主线推进',
        },
      ],
      'node-2',
    );

    expect(result).toHaveLength(2);
    expect(result[1]).toMatchObject({
      fromNodeId: 'node-2',
      toNodeId: 'node-3',
      triggerRule: '完成第 2 幕后进入第 3 幕',
    });

    const deduped = addBranchFromNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '开场',
        },
        {
          nodeId: 'node-2',
          nodeType: 'INVESTIGATION',
          stageOrder: 2,
          summary: '调查',
        },
        {
          nodeId: 'node-3',
          nodeType: 'ENDING',
          stageOrder: 3,
          summary: '结局',
        },
      ],
      result,
      'node-2',
    );

    expect(deduped).toHaveLength(2);
  });

  it('keeps a valid active node id for the canvas editor', () => {
    expect(
      ensureActiveNodeId(
        [
          {
            nodeId: 'node-1',
            nodeType: 'OPENING',
            stageOrder: 1,
            summary: '开场',
          },
          {
            nodeId: 'node-3',
            nodeType: 'ENDING',
            stageOrder: 2,
            summary: '结局',
          },
        ],
        'node-3',
      ),
    ).toBe('node-3');

    expect(
      ensureActiveNodeId(
        [
          {
            nodeId: 'node-1',
            nodeType: 'OPENING',
            stageOrder: 1,
            summary: '开场',
          },
          {
            nodeId: 'node-3',
            nodeType: 'ENDING',
            stageOrder: 2,
            summary: '结局',
          },
        ],
        'node-2',
      ),
    ).toBe('node-1');
  });

  it('normalizes unsupported node types into editable stage types', () => {
    const result = appendNode(
      [
        {
          nodeId: 'node-1',
          nodeType: 'UNKNOWN',
          stageOrder: 1,
          summary: '开场',
        },
      ],
      [],
    );

    expect(result.nodes[0]).toMatchObject({
      nodeId: 'node-1',
      nodeType: 'OPENING',
      stageOrder: 1,
    });
    expect(result.nodes[1]).toMatchObject({
      nodeId: 'node-2',
      nodeType: 'INVESTIGATION',
      stageOrder: 2,
    });
  });

  it('appends ai candidates to the tail when operation mode is append', () => {
    const result = mergeAiCandidate(
      [
        {
          nodeId: 'node-1',
          nodeType: 'OPENING',
          stageOrder: 1,
          summary: '夜宴开场',
        },
      ],
      [],
      {
        operationMode: 'append',
        nodes: [
          {
            nodeType: 'INVESTIGATION',
            summary: '账册残页现身，旧案重开。',
          },
        ],
        branches: ['完成夜宴试探后进入旧案调查。'],
      },
      'node-1',
    );

    expect(result.nodes.map((item) => item.summary)).toEqual([
      '夜宴开场',
      '账册残页现身，旧案重开。',
    ]);
    expect(result.branches.at(-1)).toMatchObject({
      fromNodeId: 'node-1',
      toNodeId: 'node-2',
      triggerRule: '完成夜宴试探后进入旧案调查。',
    });
  });

  it('inserts ai candidates after the selected node when operation mode is insert_after', () => {
    const result = mergeAiCandidate(
      [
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
          nodeType: 'ENDING',
          stageOrder: 3,
          summary: '祠堂对质',
        },
      ],
      [
        {
          branchId: 'branch-1',
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
          triggerRule: '原主线进入调查',
        },
      ],
      {
        operationMode: 'insert_after',
        nodes: [
          {
            nodeType: 'TWIST',
            summary: '账册残页现身，旧案被重新提起。',
          },
        ],
        branches: ['完成第一幕追问后切入旧案调查。'],
      },
      'node-1',
    );

    expect(result.nodes.map((item) => item.summary)).toEqual([
      '夜宴开场',
      '账册残页现身，旧案被重新提起。',
      '侍从失踪',
      '祠堂对质',
    ]);
    expect(result.nodes[1]).toMatchObject({
      nodeType: 'TWIST',
      stageOrder: 2,
    });
    expect(result.branches).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-4',
          triggerRule: '完成第一幕追问后切入旧案调查。',
        }),
        expect.objectContaining({
          fromNodeId: 'node-4',
          toNodeId: 'node-2',
          triggerRule: '原主线进入调查',
        }),
      ]),
    );
    expect(result.branches).not.toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-2',
        }),
      ]),
    );
  });

  it('only remaps the selected outgoing branch when insert_after targets one branch in a branching node', () => {
    const result = mergeAiCandidate(
      [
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
      [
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
      {
        operationMode: 'insert_after',
        nodes: [
          {
            nodeType: 'INVESTIGATION',
            summary: '账册残页先行曝光。',
          },
        ],
        branches: ['完成第一幕追问后切入账册残页调查。'],
      },
      'node-1',
      'node-2',
    );

    expect(result.branches).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-4',
          triggerRule: '完成第一幕追问后切入账册残页调查。',
        }),
        expect.objectContaining({
          fromNodeId: 'node-4',
          toNodeId: 'node-2',
          triggerRule: '主线进入账册调查',
        }),
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-3',
          triggerRule: '支线进入偏院密谈',
        }),
      ]),
    );
  });

  it('rewrites the selected node and keeps the rest of the plot intact when operation mode is rewrite_selected', () => {
    const result = mergeAiCandidate(
      [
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
      [],
      {
        operationMode: 'rewrite_selected',
        nodes: [
          {
            nodeType: 'CONFRONTATION',
            summary: '侍从当庭改口，矛盾提前爆发。',
          },
        ],
        branches: [],
      },
      'node-2',
    );

    expect(result.nodes).toHaveLength(2);
    expect(result.nodes[1]).toMatchObject({
      nodeId: 'node-2',
      nodeType: 'CONFRONTATION',
      summary: '侍从当庭改口，矛盾提前爆发。',
      stageOrder: 2,
    });
  });

  it('rewrites the selected node and inserts remaining ai candidates through the selected outgoing branch', () => {
    const result = mergeAiCandidate(
      [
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
          summary: '账册追查',
        },
        {
          nodeId: 'node-3',
          nodeType: 'INVESTIGATION',
          stageOrder: 3,
          summary: '偏院密谈',
        },
      ],
      [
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
      {
        operationMode: 'rewrite_selected',
        nodes: [
          {
            nodeType: 'OPENING',
            summary: '夜宴开场改写为血契显影。',
          },
          {
            nodeType: 'CONFRONTATION',
            summary: '血契显影后众人当庭对质。',
          },
        ],
        branches: ['重写主幕', '血契显影后进入对质。'],
      },
      'node-1',
      'node-2',
    );

    expect(result.nodes.map((item) => item.nodeId)).toEqual(['node-1', 'node-4', 'node-2', 'node-3']);
    expect(result.nodes[0]).toMatchObject({
      nodeId: 'node-1',
      summary: '夜宴开场改写为血契显影。',
      stageOrder: 1,
    });
    expect(result.nodes[1]).toMatchObject({
      nodeId: 'node-4',
      nodeType: 'CONFRONTATION',
      summary: '血契显影后众人当庭对质。',
      stageOrder: 2,
    });
    expect(result.branches).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-4',
          triggerRule: '血契显影后进入对质。',
        }),
        expect.objectContaining({
          fromNodeId: 'node-4',
          toNodeId: 'node-2',
          triggerRule: '主线进入账册调查',
        }),
        expect.objectContaining({
          fromNodeId: 'node-1',
          toNodeId: 'node-3',
          triggerRule: '支线进入偏院密谈',
        }),
      ]),
    );
  });
});
