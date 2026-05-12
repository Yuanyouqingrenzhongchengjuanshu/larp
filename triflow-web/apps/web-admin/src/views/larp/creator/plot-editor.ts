export interface PlotNodeDraft {
  nodeId: string;
  nodeType: string;
  stageOrder: number;
  summary: string;
}

export interface PlotBranchDraft {
  branchId: string;
  fromNodeId: string;
  toNodeId: string;
  triggerRule: string;
}

interface PlotGraphDraft {
  branches: PlotBranchDraft[];
  nodes: PlotNodeDraft[];
}

export interface PlotCandidateNodeDraft {
  nodeType: string;
  summary: string;
}

export interface PlotAiCandidateDraft {
  branches: string[];
  nodes: PlotCandidateNodeDraft[];
  operationMode?: string;
}

export const PLOT_AI_OPERATION_MODES = [
  'append',
  'insert_after',
  'rewrite_selected',
] as const;

export type PlotAiOperationMode = (typeof PLOT_AI_OPERATION_MODES)[number];

const EDITABLE_NODE_TYPES = new Set([
  'OPENING',
  'INVESTIGATION',
  'CONFRONTATION',
  'TWIST',
  'ENDING',
]);

export function appendNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
): PlotGraphDraft {
  const normalizedNodes = normalizeNodes(nodes);
  const nextStage = normalizedNodes.length + 1;
  const nextNode: PlotNodeDraft = {
    nodeId: `node-${nextStage}`,
    nodeType: normalizedNodes.length ? 'INVESTIGATION' : 'OPENING',
    stageOrder: nextStage,
    summary: '',
  };
  const previousNode = normalizedNodes.at(-1);
  const nextBranches = previousNode
    ? [
        ...branches,
        {
          branchId: `branch-${branches.length + 1}`,
          fromNodeId: previousNode.nodeId,
          toNodeId: nextNode.nodeId,
          triggerRule: `完成第 ${previousNode.stageOrder} 幕后进入下一节点`,
        },
      ]
    : branches;

  return {
    nodes: [...normalizedNodes, nextNode],
    branches: nextBranches,
  };
}

export function removeNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  nodeId: string,
): PlotGraphDraft {
  const nextNodes = normalizeNodes(nodes.filter((item) => item.nodeId !== nodeId));
  const nextBranches = branches.filter(
    (item) => item.fromNodeId !== nodeId && item.toNodeId !== nodeId,
  );

  return {
    nodes: nextNodes,
    branches: nextBranches,
  };
}

export function moveNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  nodeId: string,
  direction: 'down' | 'up',
): PlotGraphDraft {
  const nextNodes = [...nodes];
  const currentIndex = nextNodes.findIndex((item) => item.nodeId === nodeId);
  if (currentIndex < 0) {
    return {
      nodes: normalizeNodes(nextNodes),
      branches,
    };
  }

  const targetIndex = direction === 'up' ? currentIndex - 1 : currentIndex + 1;
  if (targetIndex < 0 || targetIndex >= nextNodes.length) {
    return {
      nodes: normalizeNodes(nextNodes),
      branches,
    };
  }

  const [currentNode] = nextNodes.splice(currentIndex, 1);
  if (!currentNode) {
    return {
      nodes: normalizeNodes(nextNodes),
      branches,
    };
  }

  nextNodes.splice(targetIndex, 0, currentNode);

  return {
    nodes: normalizeNodes(nextNodes),
    branches,
  };
}

export function addBranchDraft(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
): PlotBranchDraft[] {
  if (nodes.length < 2) {
    return branches;
  }

  const fromNode = nodes.at(-2);
  const toNode = nodes.at(-1);
  if (!fromNode || !toNode) {
    return branches;
  }

  return [
    ...branches,
    {
      branchId: `branch-${branches.length + 1}`,
      fromNodeId: fromNode.nodeId,
      toNodeId: toNode.nodeId,
      triggerRule: '',
    },
  ];
}

export function addBranchFromNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  fromNodeId: string,
): PlotBranchDraft[] {
  if (nodes.length < 2) {
    return branches;
  }

  const normalizedNodes = normalizeNodes(nodes);
  const fromIndex = normalizedNodes.findIndex((item) => item.nodeId === fromNodeId);
  if (fromIndex < 0) {
    return branches;
  }

  const targetNode = normalizedNodes
    .slice(fromIndex + 1)
    .find(
      (node) =>
        !branches.some(
          (branch) =>
            branch.fromNodeId === fromNodeId
            && branch.toNodeId === node.nodeId,
        ),
    );

  if (!targetNode) {
    return branches;
  }

  const fromNode = normalizedNodes[fromIndex];
  if (!fromNode) {
    return branches;
  }

  return [
    ...branches,
    {
      branchId: `branch-${branches.length + 1}`,
      fromNodeId,
      toNodeId: targetNode.nodeId,
      triggerRule: `完成第 ${fromNode.stageOrder} 幕后进入第 ${targetNode.stageOrder} 幕`,
    },
  ];
}

export function ensureActiveNodeId(
  nodes: PlotNodeDraft[],
  activeNodeId?: string,
) {
  if (!nodes.length) {
    return '';
  }

  if (activeNodeId && nodes.some((item) => item.nodeId === activeNodeId)) {
    return activeNodeId;
  }

  return nodes[0]?.nodeId ?? '';
}

export function normalizeNodes(nodes: PlotNodeDraft[]) {
  return nodes.map((item, index) => ({
    ...item,
    nodeType: normalizeNodeType(item.nodeType, index + 1),
    stageOrder: index + 1,
  }));
}

export function mergeAiCandidate(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  candidate: PlotAiCandidateDraft,
  activeNodeId: string,
  insertAfterTargetNodeId?: string,
): PlotGraphDraft {
  const mode = normalizeOperationMode(candidate.operationMode);
  if (!candidate.nodes.length) {
    return {
      nodes: normalizeNodes(nodes),
      branches: [...branches],
    };
  }

  if (mode === 'rewrite_selected') {
    return rewriteSelectedNode(nodes, branches, candidate, activeNodeId, insertAfterTargetNodeId);
  }

  if (mode === 'insert_after') {
    return insertCandidateAfterNode(nodes, branches, candidate, activeNodeId, insertAfterTargetNodeId);
  }

  return appendCandidateToTail(nodes, branches, candidate);
}

function normalizeNodeType(nodeType: string, stageOrder: number) {
  if (EDITABLE_NODE_TYPES.has(nodeType)) {
    return nodeType;
  }
  return stageOrder === 1 ? 'OPENING' : 'INVESTIGATION';
}

function normalizeOperationMode(mode?: string): PlotAiOperationMode {
  const normalizedMode = String(mode || 'append').trim();
  if (PLOT_AI_OPERATION_MODES.includes(normalizedMode as PlotAiOperationMode)) {
    return normalizedMode as PlotAiOperationMode;
  }
  return 'append';
}

function appendCandidateToTail(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  candidate: PlotAiCandidateDraft,
): PlotGraphDraft {
  const normalizedNodes = normalizeNodes(nodes.map((item) => ({ ...item })));
  const nextNodes = [...normalizedNodes];
  const nextBranches = branches.map((item) => ({ ...item }));
  const previousTail = normalizedNodes.at(-1);
  const insertedNodes = createInsertedNodes(candidate.nodes, nextNodes.length);

  insertedNodes.forEach((node, index) => {
    nextNodes.push(node);
    const previousNode = index === 0 ? previousTail : insertedNodes[index - 1];
    if (!previousNode) {
      return;
    }
    nextBranches.push(createCandidateBranch(nextBranches.length, previousNode.nodeId, node.nodeId, candidate.branches[index], previousNode.stageOrder, node.stageOrder));
  });

  return {
    nodes: normalizeNodes(nextNodes),
    branches: nextBranches,
  };
}

function insertCandidateAfterNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  candidate: PlotAiCandidateDraft,
  activeNodeId: string,
  insertAfterTargetNodeId?: string,
): PlotGraphDraft {
  const normalizedNodes = normalizeNodes(nodes.map((item) => ({ ...item })));
  const insertIndex = normalizedNodes.findIndex((item) => item.nodeId === activeNodeId);
  if (insertIndex < 0) {
    return appendCandidateToTail(normalizedNodes, branches, candidate);
  }

  const nextNodes = [...normalizedNodes];
  const nextBranches = branches.map((item) => ({ ...item }));
  const insertedNodes = createInsertedNodes(candidate.nodes, nextNodes.length);
  nextNodes.splice(insertIndex + 1, 0, ...insertedNodes);

  insertedNodes.forEach((node, index) => {
    const previousNode = index === 0 ? normalizedNodes[insertIndex] : insertedNodes[index - 1];
    if (!previousNode) {
      return;
    }
    nextBranches.push(createCandidateBranch(nextBranches.length, previousNode.nodeId, node.nodeId, candidate.branches[index], previousNode.stageOrder, node.stageOrder));
  });

  const insertedHead = insertedNodes[0];
  const insertedTail = insertedNodes.at(-1);
  if (insertedHead && insertedTail) {
    remapOutgoingBranches(
      nextBranches,
      activeNodeId,
      insertedHead.nodeId,
      insertedTail.nodeId,
      insertAfterTargetNodeId,
    );
  }

  return {
    nodes: normalizeNodes(nextNodes),
    branches: nextBranches,
  };
}

function rewriteSelectedNode(
  nodes: PlotNodeDraft[],
  branches: PlotBranchDraft[],
  candidate: PlotAiCandidateDraft,
  activeNodeId: string,
  insertAfterTargetNodeId?: string,
): PlotGraphDraft {
  const normalizedNodes = normalizeNodes(nodes.map((item) => ({ ...item })));
  const targetIndex = normalizedNodes.findIndex((item) => item.nodeId === activeNodeId);
  if (targetIndex < 0) {
    return appendCandidateToTail(normalizedNodes, branches, candidate);
  }

  const [firstCandidate, ...restCandidates] = candidate.nodes;
  const nextNodes = [...normalizedNodes];
  const targetNode = nextNodes[targetIndex];
  if (!firstCandidate || !targetNode) {
    return {
      nodes: normalizedNodes,
      branches: branches.map((item) => ({ ...item })),
    };
  }

  nextNodes[targetIndex] = {
    ...targetNode,
    nodeType: normalizeNodeType(firstCandidate.nodeType, targetNode.stageOrder),
    summary: firstCandidate.summary,
  };

  if (!restCandidates.length) {
    return {
      nodes: normalizeNodes(nextNodes),
      branches: branches.map((item) => ({ ...item })),
    };
  }

  return insertCandidateAfterNode(
    nextNodes,
    branches,
    {
      ...candidate,
      nodes: restCandidates,
      branches: candidate.branches.slice(1),
      operationMode: 'insert_after',
    },
    activeNodeId,
    insertAfterTargetNodeId,
  );
}

function createInsertedNodes(
  nodes: PlotCandidateNodeDraft[],
  offset: number,
) {
  return nodes.map((node, index) => ({
    nodeId: `node-${offset + index + 1}`,
    nodeType: normalizeNodeType(node.nodeType, offset + index + 1),
    stageOrder: offset + index + 1,
    summary: node.summary,
  }));
}

function createCandidateBranch(
  currentBranchCount: number,
  fromNodeId: string,
  toNodeId: string,
  triggerRule: string | undefined,
  fromStageOrder: number,
  toStageOrder: number,
): PlotBranchDraft {
  return {
    branchId: `branch-${currentBranchCount + 1}`,
    fromNodeId,
    toNodeId,
    triggerRule: triggerRule || `完成第 ${fromStageOrder} 幕后推进到第 ${toStageOrder} 幕`,
  };
}

function remapOutgoingBranches(
  branches: PlotBranchDraft[],
  fromNodeId: string,
  insertedHeadNodeId: string,
  nextFromNodeId: string,
  targetToNodeId?: string,
) {
  const remapCandidates = branches.filter((branch) =>
    branch.fromNodeId === fromNodeId
    && branch.toNodeId !== insertedHeadNodeId
    && (!targetToNodeId || branch.toNodeId === targetToNodeId),
  );

  if (!targetToNodeId && remapCandidates.length > 1) {
    return;
  }

  for (const branch of branches) {
    if (branch.fromNodeId !== fromNodeId) {
      continue;
    }
    if (branch.toNodeId === insertedHeadNodeId) {
      continue;
    }
    if (targetToNodeId && branch.toNodeId !== targetToNodeId) {
      continue;
    }
    if (!targetToNodeId && remapCandidates.length > 1) {
      continue;
    }
    branch.fromNodeId = nextFromNodeId;
  }
}
