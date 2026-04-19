package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewDecisionDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AdminSessionDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ReviewDecisionResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReviewVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionRiskEventVO;
import com.glowxq.triflow.business.larp.service.impl.LarpAdminServiceImpl;
import com.mybatisflex.core.paginate.Page;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LarpAdminServiceMainFlowTest {

    @Test
    void shouldExposePendingReviewScriptsInQueue() {
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpAdminServiceImpl service = new LarpAdminServiceImpl(scriptMapper, versionMapper);

        LarpScript script = new LarpScript();
        script.setId(1001L);
        script.setTitle("锦衣夜宴");
        script.setCreatorId(9527L);
        script.setCurrentVersionId(2001L);
        script.setUpdateTime(LocalDateTime.of(2026, 4, 11, 13, 30));

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(2001L);
        version.setScriptId(1001L);
        version.setReleaseStatus("PENDING_REVIEW");
        version.setUpdateTime(LocalDateTime.of(2026, 4, 11, 13, 30));

        when(scriptMapper.selectByKeyword(null)).thenReturn(List.of(script));
        when(versionMapper.selectOneById(2001L)).thenReturn(version);

        Page<ScriptReviewVO> page = service.pageReviewQueue(null);

        assertEquals(1L, page.getTotalRow());
        assertEquals(1, page.getRecords().size());
        assertEquals("锦衣夜宴", page.getRecords().getFirst().getTitle());
        assertEquals("PENDING_REVIEW", page.getRecords().getFirst().getReviewStatus());
        assertEquals(2001L, page.getRecords().getFirst().getVersionId());
    }

    @Test
    void shouldUpdateReleaseStatusWhenAdminApprovesScript() {
        LarpScriptMapper scriptMapper = mock(LarpScriptMapper.class);
        LarpScriptVersionMapper versionMapper = mock(LarpScriptVersionMapper.class);
        LarpAdminServiceImpl service = new LarpAdminServiceImpl(scriptMapper, versionMapper);

        LarpScript script = new LarpScript();
        script.setId(1001L);
        script.setTitle("锦衣夜宴");
        script.setCurrentVersionId(2001L);
        script.setPublishStatus("PENDING_REVIEW");

        LarpScriptVersion version = new LarpScriptVersion();
        version.setId(2001L);
        version.setScriptId(1001L);
        version.setReleaseStatus("PENDING_REVIEW");

        ReviewDecisionDTO dto = new ReviewDecisionDTO();
        dto.setDecision("APPROVE");
        dto.setReason("主链路已通过验收");

        when(scriptMapper.selectOneById(1001L)).thenReturn(script);
        when(versionMapper.selectOneById(2001L)).thenReturn(version);

        ReviewDecisionResultVO result = service.submitReviewDecision(1001L, dto);

        assertEquals(1001L, result.getScriptId());
        assertEquals(2001L, result.getVersionId());
        assertEquals("RELEASED", result.getReviewStatus());
        assertNotNull(result.getEffectiveAt());
        assertEquals("RELEASED", version.getReleaseStatus());
        assertTrue(version.getReleaseNote().contains("主链路已通过验收"));
        assertEquals("RELEASED", script.getPublishStatus());
        verify(versionMapper).update(version);
        verify(scriptMapper).update(script);
    }

    @Test
    void shouldProvideRiskEventAndSessionDetailSamples() {
        LarpAdminServiceImpl service = new LarpAdminServiceImpl();

        Page<SessionRiskEventVO> riskEvents = service.pageRiskEvents(null);
        AdminSessionDetailVO sessionDetail = service.getSessionDetail(8001L);

        assertFalse(riskEvents.getRecords().isEmpty());
        assertEquals("CULTURE_HIGH_RISK", riskEvents.getRecords().getFirst().getRiskType());
        assertEquals(8001L, sessionDetail.getSessionId());
        assertEquals("PLAYING", sessionDetail.getSessionStatus());
        assertFalse(sessionDetail.getRecentEvents().isEmpty());
    }
}
