package com.glowxq.triflow.business.larp.service;

import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionTimelineQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.mybatisflex.core.paginate.Page;

public interface LarpPlayerService {

    Page<ScriptCardVO> pageScripts(ScriptQueryDTO query);

    ScriptDetailVO getScriptDetail(Long scriptId);

    MatchTicketVO createMatchTicket(MatchTicketCreateDTO dto);

    MatchTicketVO getMatchTicket(Long ticketId);

    MatchTicketVO confirmMatchTicket(Long ticketId);

    MatchTicketVO cancelMatchTicket(Long ticketId);

    OpeningContextVO getOpeningContext(Long roomId);

    PlayerActiveSessionVO getActiveSession();

    void clearActiveSession();

    SessionContextVO getSessionContext(Long sessionId);

    NpcResponseVO submitAction(Long sessionId, SessionActionCreateDTO dto);

    Page<SessionTimelineItemVO> pageTimeline(Long sessionId, SessionTimelineQueryDTO query);

    SessionSettlementVO getSettlement(Long sessionId);
}
