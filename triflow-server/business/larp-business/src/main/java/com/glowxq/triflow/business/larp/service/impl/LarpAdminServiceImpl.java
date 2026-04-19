package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.common.core.common.exception.common.BusinessException;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewDecisionDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ReviewQueueQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.RiskEventQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AdminSessionDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ReviewDecisionResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReviewVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionRiskEventVO;
import com.glowxq.triflow.business.larp.service.LarpAdminService;
import com.mybatisflex.core.paginate.Page;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class LarpAdminServiceImpl implements LarpAdminService {

    private final LarpScriptMapper larpScriptMapper;
    private final LarpScriptVersionMapper larpScriptVersionMapper;

    public LarpAdminServiceImpl() {
        this(null, null);
    }

    @Autowired
    public LarpAdminServiceImpl(
            LarpScriptMapper larpScriptMapper,
            LarpScriptVersionMapper larpScriptVersionMapper
    ) {
        this.larpScriptMapper = larpScriptMapper;
        this.larpScriptVersionMapper = larpScriptVersionMapper;
    }

    @Override
    public Page<ScriptReviewVO> pageReviewQueue(ReviewQueueQueryDTO query) {
        if (larpScriptMapper == null || larpScriptVersionMapper == null) {
            return emptyPage(query);
        }

        String desiredStatus = StringUtils.defaultIfBlank(query == null ? null : query.getReviewStatus(), "PENDING_REVIEW");
        List<ScriptReviewVO> records = larpScriptMapper.selectByKeyword(query == null ? null : query.getKeyword()).stream()
                .map(this::toReviewItem)
                .filter(Objects::nonNull)
                .filter(item -> StringUtils.equalsIgnoreCase(item.getReviewStatus(), desiredStatus))
                .sorted(Comparator.comparing(
                        ScriptReviewVO::getSubmittedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
        return pageRecords(records, query);
    }

    @Override
    public ReviewDecisionResultVO submitReviewDecision(Long scriptId, ReviewDecisionDTO dto) {
        if (larpScriptMapper == null || larpScriptVersionMapper == null) {
            throw new BusinessException("治理服务未接入持久化存储");
        }

        LarpScript script = larpScriptMapper.selectOneById(scriptId);
        if (script == null) {
            throw new BusinessException("待审核剧本不存在");
        }

        LarpScriptVersion version = resolveDecisionVersion(script);
        if (version == null) {
            throw new BusinessException("待审核版本不存在");
        }

        String decision = StringUtils.upperCase(StringUtils.trimToEmpty(dto == null ? null : dto.getDecision()));
        if (StringUtils.isBlank(decision)) {
            throw new BusinessException("审核结论不能为空");
        }

        String nextStatus = switch (decision) {
            case "APPROVE" -> "RELEASED";
            case "REJECT" -> "REJECTED";
            case "RETURN_FOR_UPDATE" -> "RETURN_FOR_UPDATE";
            default -> throw new BusinessException("不支持的审核结论");
        };

        LocalDateTime now = LocalDateTime.now();
        version.setReleaseStatus(nextStatus);
        version.setReleaseNote(buildReviewNote(decision, dto == null ? null : dto.getReason()));
        version.setUpdateTime(now);

        if (StringUtils.equals(nextStatus, "RELEASED")) {
            script.setPublishStatus("RELEASED");
        } else if (StringUtils.equals(nextStatus, "REJECTED")) {
            script.setPublishStatus("REJECTED");
        } else {
            script.setPublishStatus("DRAFT");
        }
        script.setUpdateTime(now);

        larpScriptVersionMapper.update(version);
        larpScriptMapper.update(script);

        ReviewDecisionResultVO vo = new ReviewDecisionResultVO();
        vo.setScriptId(scriptId);
        vo.setVersionId(version.getId());
        vo.setReviewStatus(nextStatus);
        vo.setEffectiveAt(now);
        return vo;
    }

    @Override
    public Page<SessionRiskEventVO> pageRiskEvents(RiskEventQueryDTO query) {
        List<SessionRiskEventVO> records = buildRiskEventSamples().stream()
                .filter(item -> query == null || query.getSessionId() == null || Objects.equals(item.getSessionId(), query.getSessionId()))
                .toList();
        return pageRecords(records, query);
    }

    @Override
    public AdminSessionDetailVO getSessionDetail(Long sessionId) {
        AdminSessionDetailVO vo = new AdminSessionDetailVO();
        vo.setSessionId(sessionId);
        vo.setRoomId(7001L);
        vo.setScriptId(1001L);
        vo.setSessionStatus("PLAYING");
        vo.setCurrentStageId("stage-investigation");
        vo.setRiskSummary("礼制称谓冲突已被标记，需要人工复核。");

        AdminSessionDetailVO.RecentEventVO event = new AdminSessionDetailVO.RecentEventVO();
        event.setEventId("event-memory");
        event.setSummary("系统已记录关键记忆：血迹木牌与更夫口供形成关联。");
        event.setOccurredAt(LocalDateTime.of(2026, 4, 11, 13, 46));
        vo.setRecentEvents(List.of(event));
        return vo;
    }

    private ScriptReviewVO toReviewItem(LarpScript script) {
        LarpScriptVersion version = resolveDecisionVersion(script);
        if (version == null) {
            return null;
        }

        ScriptReviewVO vo = new ScriptReviewVO();
        vo.setScriptId(script.getId());
        vo.setVersionId(version.getId());
        vo.setTitle(script.getTitle());
        vo.setCreatorId(script.getCreatorId() == null ? "待确认" : String.valueOf(script.getCreatorId()));
        vo.setReviewStatus(StringUtils.defaultIfBlank(version.getReleaseStatus(), "DRAFT"));
        vo.setSubmittedAt(firstNonNull(version.getUpdateTime(), version.getCreateTime(), script.getUpdateTime(), script.getCreateTime()));
        return vo;
    }

    private LarpScriptVersion resolveDecisionVersion(LarpScript script) {
        if (script == null || larpScriptVersionMapper == null) {
            return null;
        }
        if (script.getCurrentVersionId() != null) {
            LarpScriptVersion version = larpScriptVersionMapper.selectOneById(script.getCurrentVersionId());
            if (version != null) {
                return version;
            }
        }
        return larpScriptVersionMapper.selectByScriptId(script.getId()).stream()
                .findFirst()
                .orElse(null);
    }

    private List<SessionRiskEventVO> buildRiskEventSamples() {
        SessionRiskEventVO first = new SessionRiskEventVO();
        first.setRiskEventId(1L);
        first.setSessionId(8001L);
        first.setRiskType("CULTURE_HIGH_RISK");
        first.setScriptId(1001L);
        first.setSessionStatus("PLAYING");
        first.setOccurredAt(LocalDateTime.of(2026, 4, 11, 13, 45));
        first.setSummary("AI 对礼制称谓给出高风险表述。");

        SessionRiskEventVO second = new SessionRiskEventVO();
        second.setRiskEventId(2L);
        second.setSessionId(8002L);
        second.setRiskType("STATE_CONFLICT");
        second.setScriptId(1002L);
        second.setSessionStatus("SETTLING");
        second.setOccurredAt(LocalDateTime.of(2026, 4, 11, 13, 47));
        second.setSummary("会话状态与剧情阶段记录不一致，建议管理员复核。");
        return List.of(first, second);
    }

    private String buildReviewNote(String decision, String reason) {
        if (StringUtils.isBlank(reason)) {
            return "审核结果：" + decision;
        }
        return "审核结果：" + decision + "；审核说明：" + reason.trim();
    }

    private <T> Page<T> emptyPage(PageQuery query) {
        long pageNum = query == null ? 1L : query.getPageNum();
        long pageSize = query == null ? 10L : query.getPageSize();
        return new Page<>(List.of(), pageNum, pageSize, 0L);
    }

    private <T> Page<T> pageRecords(List<T> allRecords, PageQuery query) {
        long pageNum = query == null || query.getPageNum() <= 0 ? 1L : query.getPageNum();
        long pageSize = query == null || query.getPageSize() <= 0 ? 10L : query.getPageSize();
        int fromIndex = (int) Math.min(allRecords.size(), (pageNum - 1) * pageSize);
        int toIndex = (int) Math.min(allRecords.size(), fromIndex + pageSize);
        List<T> records = allRecords.subList(fromIndex, toIndex).stream().collect(Collectors.toList());
        return new Page<>(records, pageNum, pageSize, allRecords.size());
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        if (values == null) {
            return null;
        }
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
