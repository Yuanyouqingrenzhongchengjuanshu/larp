import type {
  AdminReviewQueueItem,
  AdminReviewQueueQuery,
  AdminRiskEventQuery,
  AdminRiskEventVO,
  AdminSessionDetailVO,
  LarpPageResult,
  ReviewDecisionDTO,
  ReviewDecisionResult,
} from './types';

import { requestClient } from '#/api/request';

const ADMIN_BASE_URL = '/larp/admin';

export type {
  AdminReviewQueueItem,
  AdminReviewQueueQuery,
  AdminRiskEventQuery,
  AdminRiskEventVO,
  AdminSessionDetailVO,
  ReviewDecisionDTO,
  ReviewDecisionResult,
} from './types';

export async function getAdminReviewQueue(params?: AdminReviewQueueQuery) {
  return requestClient.get<LarpPageResult<AdminReviewQueueItem>>(
    `${ADMIN_BASE_URL}/scripts/review-queue`,
    { params },
  );
}

export async function submitReviewDecision(
  scriptId: string,
  data: ReviewDecisionDTO,
) {
  return requestClient.post<ReviewDecisionResult>(
    `${ADMIN_BASE_URL}/scripts/${scriptId}/review-decisions`,
    data,
  );
}

export async function getAdminRiskEvents(params?: AdminRiskEventQuery) {
  return requestClient.get<LarpPageResult<AdminRiskEventVO>>(
    `${ADMIN_BASE_URL}/sessions/risk-events`,
    { params },
  );
}

export async function getAdminSessionDetail(sessionId: string) {
  return requestClient.get<AdminSessionDetailVO>(
    `${ADMIN_BASE_URL}/sessions/${sessionId}`,
  );
}
