import type {
  LarpPageResult,
  MatchTicketCreateDTO,
  MatchTicketVO,
  PlayerActiveSessionVO,
  PlayerScriptCard,
  PlayerScriptDetail,
  PlayerScriptPageQuery,
  RoomOpeningVO,
  SessionActionDTO,
  SessionActionResult,
  SessionContextVO,
  SessionSettlementVO,
  SessionTimelineItem,
} from './types';

import { requestClient } from '#/api/request';

const PLAYER_BASE_URL = '/larp/player';

export type {
  MatchTicketCreateDTO,
  MatchTicketVO,
  PlayerActiveSessionVO,
  PlayerScriptCard,
  PlayerScriptDetail,
  PlayerScriptPageQuery,
  RoomOpeningVO,
  SessionActionDTO,
  SessionActionResult,
  SessionContextVO,
  SessionSettlementVO,
  SessionTimelineItem,
} from './types';

interface RawLarpPageResult<T> {
  items?: T[];
  records?: T[];
  total?: number;
  totalRow?: number;
}

export interface SessionTimelineQuery {
  eventType?: string;
  pageNum?: number;
  pageSize?: number;
}

export async function getPlayerScriptPage(params?: PlayerScriptPageQuery) {
  const result = await requestClient.get<RawLarpPageResult<PlayerScriptCard>>(
    `${PLAYER_BASE_URL}/scripts`,
    { params },
  );

  const items = Array.isArray(result.items)
    ? result.items
    : Array.isArray(result.records)
      ? result.records
      : [];
  const total = Number(result.total ?? result.totalRow ?? items.length);

  return {
    items,
    total,
  } satisfies LarpPageResult<PlayerScriptCard>;
}

export async function getPlayerScriptDetail(scriptId: string) {
  return requestClient.get<PlayerScriptDetail>(
    `${PLAYER_BASE_URL}/scripts/${scriptId}`,
  );
}

export async function createMatchTicket(data: MatchTicketCreateDTO) {
  return requestClient.post<MatchTicketVO>(
    `${PLAYER_BASE_URL}/match-tickets`,
    data,
  );
}

export async function getMatchTicketDetail(ticketId: string) {
  return requestClient.get<MatchTicketVO>(
    `${PLAYER_BASE_URL}/match-tickets/${ticketId}`,
  );
}

export async function acceptMatchTicket(ticketId: string) {
  return requestClient.post<MatchTicketVO>(
    `${PLAYER_BASE_URL}/match-tickets/${ticketId}/accept`,
  );
}

export async function cancelMatchTicket(ticketId: string) {
  return requestClient.delete<MatchTicketVO>(
    `${PLAYER_BASE_URL}/match-tickets/${ticketId}`,
  );
}

export async function getRoomOpening(roomId: string) {
  return requestClient.get<RoomOpeningVO>(
    `${PLAYER_BASE_URL}/rooms/${roomId}/opening`,
  );
}

export async function getActivePlayerSession() {
  return requestClient.get<PlayerActiveSessionVO | null>(
    `${PLAYER_BASE_URL}/active-session`,
  );
}

export async function clearActivePlayerSession() {
  return requestClient.delete<void>(
    `${PLAYER_BASE_URL}/active-session`,
  );
}

export async function getSessionContext(sessionId: string) {
  return requestClient.get<SessionContextVO>(
    `${PLAYER_BASE_URL}/sessions/${sessionId}/context`,
  );
}

export async function submitSessionAction(
  sessionId: string,
  data: SessionActionDTO,
) {
  return requestClient.post<SessionActionResult>(
    `${PLAYER_BASE_URL}/sessions/${sessionId}/actions`,
    data,
  );
}

export async function getSessionTimeline(sessionId: string, params?: SessionTimelineQuery) {
  const result = await requestClient.get<RawLarpPageResult<SessionTimelineItem>>(
    `${PLAYER_BASE_URL}/sessions/${sessionId}/timeline`,
    { params },
  );

  return Array.isArray(result.items)
    ? result.items
    : Array.isArray(result.records)
      ? result.records
      : [];
}

export function buildSessionStreamUrl(sessionId: string) {
  return `${PLAYER_BASE_URL}/sessions/${sessionId}/stream`;
}

export async function getSessionSettlement(sessionId: string) {
  return requestClient.get<SessionSettlementVO>(
    `${PLAYER_BASE_URL}/sessions/${sessionId}/settlement`,
  );
}
