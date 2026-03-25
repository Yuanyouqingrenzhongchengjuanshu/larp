package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewDecisionDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewQueueQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.RiskEventQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AdminSessionDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReviewVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionRiskEventVO;
import com.glowxq.triflow.business.larp.service.LarpAdminService;
import com.mybatisflex.core.paginate.Page;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LarpAdminServiceImpl implements LarpAdminService {

    @Override
    public Page<ScriptReviewVO> pageReviewQueue(ReviewQueueQueryDTO query) {
        return emptyPage(query);
    }

    @Override
    public boolean submitReviewDecision(Long scriptId, ReviewDecisionDTO dto) {
        return true;
    }

    @Override
    public Page<SessionRiskEventVO> pageRiskEvents(RiskEventQueryDTO query) {
        return emptyPage(query);
    }

    @Override
    public AdminSessionDetailVO getSessionDetail(Long sessionId) {
        AdminSessionDetailVO vo = new AdminSessionDetailVO();
        vo.setId(sessionId);
        vo.setRoomId(1L);
        vo.setScriptVersionId(1L);
        vo.setCurrentNodeId(1L);
        vo.setSessionStatus(0);
        vo.setRoundNo(1);
        return vo;
    }

    private <T> Page<T> emptyPage(PageQuery query) {
        long pageNum = query == null ? 1L : query.getPageNum();
        long pageSize = query == null ? 10L : query.getPageSize();
        return new Page<>(List.of(), pageNum, pageSize, 0L);
    }
}
