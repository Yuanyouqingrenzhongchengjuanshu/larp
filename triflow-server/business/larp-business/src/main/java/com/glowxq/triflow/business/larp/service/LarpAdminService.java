package com.glowxq.triflow.business.larp.service;

import com.glowxq.triflow.business.larp.pojo.dto.ReviewDecisionDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewQueueQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.RiskEventQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AdminSessionDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ReviewDecisionResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReviewVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionRiskEventVO;
import com.mybatisflex.core.paginate.Page;

public interface LarpAdminService {

    Page<ScriptReviewVO> pageReviewQueue(ReviewQueueQueryDTO query);

    ReviewDecisionResultVO submitReviewDecision(Long scriptId, ReviewDecisionDTO dto);

    Page<SessionRiskEventVO> pageRiskEvents(RiskEventQueryDTO query);

    AdminSessionDetailVO getSessionDetail(Long sessionId);
}
