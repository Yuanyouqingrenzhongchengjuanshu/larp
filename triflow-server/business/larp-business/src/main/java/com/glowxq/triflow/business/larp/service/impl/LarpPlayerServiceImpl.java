package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.common.core.common.exception.common.BusinessException;
import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MatchTicketCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionActionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.SessionTimelineQueryDTO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.MatchTicketVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.pojo.vo.OpeningContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.LarpPlayerService;
import com.mybatisflex.core.paginate.Page;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LarpPlayerServiceImpl implements LarpPlayerService {

    private static final long SUCCESS_SCRIPT_ID = 1001L;
    private static final long FAILURE_SCRIPT_ID = 1002L;
    private static final long UNAVAILABLE_SCRIPT_ID = 1003L;
    private static final String STAGE_OPENING = "stage-opening";
    private static final String STAGE_INVESTIGATION = "stage-investigation";

    private final AtomicLong ticketIdSequence = new AtomicLong(9000L);
    private final AtomicLong roomIdSequence = new AtomicLong(7000L);
    private final AtomicLong sessionIdSequence = new AtomicLong(8000L);
    private final AtomicLong actionIdSequence = new AtomicLong(6000L);
    private final AtomicLong eventIdSequence = new AtomicLong(5000L);

    private final LarpInternalAiService larpInternalAiService;

    private final Map<Long, DemoScript> scripts = Map.of(
            SUCCESS_SCRIPT_ID, new DemoScript(
                    SUCCESS_SCRIPT_ID,
                    "可验证成功样例",
                    "国风悬疑",
                    "历史演义",
                    "用于验证大厅、匹配、房间、AI 对话与剧情推进的主链路样例剧本。",
                    4,
                    4,
                    90,
                    true,
                    "SUCCESS",
                    List.of("允许等待阶段放宽", "适合作为 MVP 成功流演示")
            ),
            FAILURE_SCRIPT_ID, new DemoScript(
                    FAILURE_SCRIPT_ID,
                    "可验证失败样例",
                    "国风志怪",
                    "神话异闻",
                    "用于验证长时间未成局时的失败回退与相近剧本建议。",
                    5,
                    5,
                    120,
                    true,
                    "FAILURE",
                    List.of("默认人数较难补齐", "适合作为失败流演示")
            ),
            UNAVAILABLE_SCRIPT_ID, new DemoScript(
                    UNAVAILABLE_SCRIPT_ID,
                    "暂不可匹配样例",
                    "国风群像",
                    "架空国风",
                    "用于演示大厅中的不可匹配状态。",
                    6,
                    6,
                    150,
                    false,
                    "UNAVAILABLE",
                    List.of("当前场次未开放")
            )
    );

    private final Map<Long, MatchTicketRuntime> ticketRuntimeMap = new ConcurrentHashMap<>();
    private final Map<String, Long> clientRequestIndex = new ConcurrentHashMap<>();
    private final Map<Long, OpeningContextVO> openingContextMap = new ConcurrentHashMap<>();
    private final Map<Long, SessionContextVO> sessionContextMap = new ConcurrentHashMap<>();
    private final Map<Long, List<SessionTimelineItemVO>> sessionTimelineMap = new ConcurrentHashMap<>();
    private final Map<Long, SessionSettlementVO> settlementMap = new ConcurrentHashMap<>();
    private final Map<Long, List<NpcResponseVO.MemoryWrite>> sessionMemoryMap = new ConcurrentHashMap<>();

    public LarpPlayerServiceImpl() {
        this(new LarpInternalAiServiceImpl());
    }

    public LarpPlayerServiceImpl(LarpInternalAiService larpInternalAiService) {
        this.larpInternalAiService = larpInternalAiService;
    }

    @Override
    public Page<ScriptCardVO> pageScripts(ScriptQueryDTO query) {
        List<ScriptCardVO> allRecords = scripts.values().stream()
                .filter(script -> matchesScript(script, query))
                .sorted(Comparator.comparing(DemoScript::scriptId))
                .map(this::toScriptCard)
                .toList();
        return pageRecords(allRecords, query);
    }

    @Override
    public ScriptDetailVO getScriptDetail(Long scriptId) {
        return toScriptDetail(requireScript(scriptId));
    }

    @Override
    public MatchTicketVO createMatchTicket(MatchTicketCreateDTO dto) {
        DemoScript script = requireScript(dto.getScriptId());
        if (!script.matchAvailability()) {
            throw new BusinessException("剧本当前不可进入匹配");
        }

        String clientRequestId = normalizeClientRequestId(dto.getClientRequestId());
        if (clientRequestId != null && clientRequestIndex.containsKey(clientRequestId)) {
            return toMatchTicket(ticketRuntimeMap.get(clientRequestIndex.get(clientRequestId)));
        }

        long ticketId = ticketIdSequence.incrementAndGet();
        MatchTicketRuntime runtime = new MatchTicketRuntime();
        runtime.ticketId = ticketId;
        runtime.scriptId = script.scriptId();
        runtime.scenario = script.matchScenario();
        runtime.matchStatus = "PENDING_MATCH";
        runtime.waitStage = 1;
        runtime.enqueueTime = LocalDateTime.now();
        runtime.lastUpdatedAt = runtime.enqueueTime;
        runtime.allowRelaxation = !Boolean.FALSE.equals(dto.getAllowRelaxation());
        runtime.clientRequestId = clientRequestId;
        runtime.experienceLevel = dto.getExperienceLevel();
        runtime.estimatedWaitSeconds = "FAILURE".equals(script.matchScenario()) ? 60 : 18;
        runtime.suggestions = buildInitialSuggestions(script);

        ticketRuntimeMap.put(ticketId, runtime);
        if (clientRequestId != null) {
            clientRequestIndex.put(clientRequestId, ticketId);
        }
        return toMatchTicket(runtime);
    }

    @Override
    public MatchTicketVO getMatchTicket(Long ticketId) {
        MatchTicketRuntime runtime = requireTicket(ticketId);
        advanceTicket(runtime);
        return toMatchTicket(runtime);
    }

    @Override
    public MatchTicketVO cancelMatchTicket(Long ticketId) {
        MatchTicketRuntime runtime = requireTicket(ticketId);
        if (!isTerminalStatus(runtime.matchStatus)) {
            runtime.matchStatus = "CANCELLED";
            runtime.status = 4;
            runtime.cancelledAt = LocalDateTime.now();
            runtime.lastUpdatedAt = runtime.cancelledAt;
            runtime.suggestions = List.of("已退出当前匹配", "可以返回大厅重新选择剧本");
            runtime.fallbackSuggestion = "当前匹配已取消，可返回大厅重新入队";
        }
        return toMatchTicket(runtime);
    }

    @Override
    public OpeningContextVO getOpeningContext(Long roomId) {
        OpeningContextVO vo = openingContextMap.get(roomId);
        if (vo == null) {
            throw new BusinessException("房间不存在或尚未完成成局");
        }
        return vo;
    }

    @Override
    public SessionContextVO getSessionContext(Long sessionId) {
        SessionContextVO vo = sessionContextMap.get(sessionId);
        if (vo == null) {
            throw new BusinessException("会话不存在");
        }
        vo.setRecentEvents(buildRecentEvents(sessionId));
        return vo;
    }

    @Override
    public NpcResponseVO submitAction(Long sessionId, SessionActionCreateDTO dto) {
        SessionContextVO session = requireSession(sessionId);
        validateAction(session, dto);

        appendTimeline(sessionId, "PLAYER_ACTION", "PLAYER", dto.getContent());

        NpcRespondRequestDTO requestDTO = new NpcRespondRequestDTO();
        requestDTO.setSessionId(sessionId);
        requestDTO.setRoomId(session.getRoomId());
        requestDTO.setScriptId(session.getScriptId());
        requestDTO.setRoleId(dto.getTargetRoleId() == null ? 3001L : dto.getTargetRoleId());
        requestDTO.setPlayerId(dto.getActorId());
        requestDTO.setCurrentStageId(session.getCurrentStageId());
        requestDTO.setVisibleClues(session.getVisibleClues().stream()
                .map(SessionContextVO.VisibleClue::getTitle)
                .toList());
        requestDTO.setRecentEvents(session.getRecentEvents().stream()
                .map(SessionContextVO.RecentEvent::getSummary)
                .toList());
        requestDTO.setUserInput(dto.getContent());

        NpcResponseVO aiResponse = larpInternalAiService.npcRespond(requestDTO);
        ConsistencyCheckVO consistencyCheck = larpInternalAiService.checkConsistency(
                buildConsistencyCheck(sessionId, aiResponse.getReplyText())
        );

        long actionId = actionIdSequence.incrementAndGet();
        String previousStageId = session.getCurrentStageId();
        String currentStageId = previousStageId;
        String currentStageName = session.getCurrentStageName();

        List<NpcResponseVO.ClueUpdate> clueUpdates = new ArrayList<>();
        if (shouldAdvanceToInvestigation(session, dto, aiResponse)) {
            currentStageId = STAGE_INVESTIGATION;
            currentStageName = "调查追问";
            clueUpdates.add(discoverLedgerClue(session));
        }

        session.setSessionVersion(session.getSessionVersion() + 1);
        session.setCurrentStageId(currentStageId);
        session.setCurrentStageName(currentStageName);

        appendNpcReplyEvents(sessionId, aiResponse);

        List<NpcResponseVO.MemoryWrite> memoryWrites = normalizeMemoryWrites(aiResponse);
        if (!memoryWrites.isEmpty()) {
            storeMemory(sessionId, memoryWrites);
        }

        NpcResponseVO response = new NpcResponseVO();
        response.setActionId(String.valueOf(actionId));
        response.setAccepted(Boolean.TRUE);
        response.setRequestId(firstNonBlank(aiResponse.getRequestId(), dto.getClientActionId(), dto.getClientRequestId()));
        response.setSessionVersion(session.getSessionVersion());
        response.setResponseMode(firstNonBlank(aiResponse.getResponseMode(), "TEXT"));
        response.setReplyText(aiResponse.getReplyText());
        response.setNextNodeId(aiResponse.getNextNodeId());
        response.setNpcReplies(aiResponse.getNpcReplies() == null ? List.of() : aiResponse.getNpcReplies());
        response.setSceneAction(aiResponse.getSceneAction());
        response.setClueUpdates(clueUpdates);
        response.setMemoryWrites(memoryWrites);
        response.setSettlementReady(Boolean.FALSE);
        if (!Objects.equals(previousStageId, currentStageId)) {
            NpcResponseVO.StageTransition stageTransition = new NpcResponseVO.StageTransition();
            stageTransition.setFromStageId(previousStageId);
            stageTransition.setToStageId(currentStageId);
            stageTransition.setToStageName(currentStageName);
            response.setStageTransition(stageTransition);
            appendTimeline(
                    sessionId,
                    "STAGE_TRANSITION",
                    "SYSTEM",
                    "剧情已从 " + previousStageId + " 推进到 " + currentStageId
            );
        }
        if (consistencyCheck != null && Boolean.FALSE.equals(consistencyCheck.getPassed())) {
            response.setRiskNotice(String.join("；", consistencyCheck.getWarnings()));
        }

        session.setRecentEvents(buildRecentEvents(sessionId));
        return response;
    }

    @Override
    public Page<SessionTimelineItemVO> pageTimeline(Long sessionId, SessionTimelineQueryDTO query) {
        requireSession(sessionId);
        return pageRecords(sessionTimelineMap.getOrDefault(sessionId, List.of()), query);
    }

    @Override
    public SessionSettlementVO getSettlement(Long sessionId) {
        SessionSettlementVO vo = settlementMap.get(sessionId);
        if (vo == null) {
            throw new BusinessException("结算结果不存在");
        }
        return vo;
    }

    private void validateAction(SessionContextVO session, SessionActionCreateDTO dto) {
        if (session == null) {
            throw new BusinessException("会话不存在");
        }
        if (dto == null || isBlank(dto.getContent())) {
            throw new BusinessException("互动内容不能为空");
        }
        if (!Objects.equals("PLAYING", session.getSessionStatus())) {
            throw new BusinessException("当前会话状态不允许继续互动");
        }
        if (dto.getExpectedStageId() != null
                && !Objects.equals(dto.getExpectedStageId(), session.getCurrentStageId())) {
            throw new BusinessException("当前剧情阶段已更新，请刷新后重试");
        }
        String actionType = firstNonBlank(dto.getActionType(), "SPEAK");
        if (session.getAllowedActions() == null || !session.getAllowedActions().contains(actionType)) {
            throw new BusinessException("当前剧情阶段不允许该动作");
        }
    }

    private ConsistencyCheckRequestDTO buildConsistencyCheck(Long sessionId, String replyText) {
        ConsistencyCheckRequestDTO dto = new ConsistencyCheckRequestDTO();
        dto.setSessionId(sessionId);
        dto.setCandidateReply(replyText);
        dto.setStrictMode(Boolean.TRUE);
        return dto;
    }

    private boolean shouldAdvanceToInvestigation(
            SessionContextVO session,
            SessionActionCreateDTO dto,
            NpcResponseVO aiResponse
    ) {
        if (!Objects.equals(STAGE_OPENING, session.getCurrentStageId())) {
            return false;
        }
        String content = dto.getContent() == null ? "" : dto.getContent();
        return content.contains("木牌")
                || content.contains("血")
                || content.contains("更夫")
                || content.contains("账房")
                || (aiResponse.getNextNodeId() != null && aiResponse.getNextNodeId() > 1L);
    }

    private NpcResponseVO.ClueUpdate discoverLedgerClue(SessionContextVO session) {
        String clueId = "ledger-corner";
        boolean exists = session.getVisibleClues().stream()
                .anyMatch(clue -> Objects.equals(clueId, clue.getClueId()));
        if (!exists) {
            SessionContextVO.VisibleClue visibleClue = new SessionContextVO.VisibleClue();
            visibleClue.setClueId(clueId);
            visibleClue.setTitle("沾血账角");
            visibleClue.setStatus("DISCOVERED");

            List<SessionContextVO.VisibleClue> updatedClues = new ArrayList<>(session.getVisibleClues());
            updatedClues.add(visibleClue);
            session.setVisibleClues(updatedClues);
        }

        NpcResponseVO.ClueUpdate clueUpdate = new NpcResponseVO.ClueUpdate();
        clueUpdate.setClueId(clueId);
        clueUpdate.setTitle("沾血账角");
        clueUpdate.setStatus("DISCOVERED");

        appendTimeline(
                session.getSessionId(),
                "CLUE_UPDATE",
                "SYSTEM",
                "新线索已入局：沾血账角"
        );
        return clueUpdate;
    }

    private void appendNpcReplyEvents(Long sessionId, NpcResponseVO aiResponse) {
        if (aiResponse.getNpcReplies() == null || aiResponse.getNpcReplies().isEmpty()) {
            appendTimeline(sessionId, "NPC_REPLY", "NPC", aiResponse.getReplyText());
            return;
        }
        for (NpcResponseVO.NpcReply npcReply : aiResponse.getNpcReplies()) {
            appendTimeline(
                    sessionId,
                    "NPC_REPLY",
                    "NPC",
                    npcReply.getRoleName() + "：" + npcReply.getReplyText()
            );
        }
    }

    private List<NpcResponseVO.MemoryWrite> normalizeMemoryWrites(NpcResponseVO aiResponse) {
        if (aiResponse.getMemoryWrites() != null && !aiResponse.getMemoryWrites().isEmpty()) {
            return aiResponse.getMemoryWrites();
        }
        return List.of();
    }

    private void storeMemory(Long sessionId, List<NpcResponseVO.MemoryWrite> memoryWrites) {
        List<NpcResponseVO.MemoryWrite> storedMemory = new ArrayList<>(
                sessionMemoryMap.getOrDefault(sessionId, List.of())
        );
        for (NpcResponseVO.MemoryWrite memoryWrite : memoryWrites) {
            MemoryUpsertRequestDTO dto = new MemoryUpsertRequestDTO();
            dto.setSessionId(sessionId);
            dto.setMemoryType(memoryWrite.getMemoryType());
            dto.setMemoryFragments(List.of(memoryWrite.getSummary()));
            if (larpInternalAiService.upsertMemory(dto)) {
                storedMemory.add(memoryWrite);
                appendTimeline(
                        sessionId,
                        "MEMORY_WRITE",
                        "SYSTEM",
                        "系统已记录关键记忆：" + memoryWrite.getSummary()
                );
            }
        }
        sessionMemoryMap.put(sessionId, storedMemory);
    }

    private SessionContextVO requireSession(Long sessionId) {
        SessionContextVO session = sessionContextMap.get(sessionId);
        if (session == null) {
            throw new BusinessException("会话不存在");
        }
        return session;
    }

    private MatchTicketRuntime requireTicket(Long ticketId) {
        MatchTicketRuntime runtime = ticketRuntimeMap.get(ticketId);
        if (runtime == null) {
            throw new BusinessException("匹配票据不存在");
        }
        return runtime;
    }

    private DemoScript requireScript(Long scriptId) {
        DemoScript script = scripts.get(scriptId);
        if (script == null) {
            throw new BusinessException("剧本不存在或不可匹配");
        }
        return script;
    }

    private void advanceTicket(MatchTicketRuntime runtime) {
        if (isTerminalStatus(runtime.matchStatus)) {
            return;
        }

        runtime.pollCount++;
        runtime.lastUpdatedAt = LocalDateTime.now();
        if ("SUCCESS".equals(runtime.scenario)) {
            if (runtime.pollCount == 1) {
                runtime.matchStatus = "PENDING_MATCH";
                runtime.status = 0;
                runtime.waitStage = 1;
                runtime.suggestions = List.of(
                        "正在按剧本人数与经验层级生成候选局",
                        "当前阶段优先保证成局质量"
                );
                return;
            }
            if (runtime.pollCount == 2) {
                runtime.matchStatus = "CANDIDATE_READY";
                runtime.status = 1;
                runtime.waitStage = 2;
                runtime.currentCandidateId = "candidate-" + runtime.ticketId;
                runtime.suggestions = List.of(
                        "已生成候选局，正在补满并锁定房间",
                        "当前候选局优先补满后进入开局准备"
                );
                return;
            }
            runtime.matchStatus = "MATCHED";
            runtime.status = 2;
            runtime.waitStage = 2;
            runtime.currentCandidateId = "candidate-" + runtime.ticketId;
            runtime.candidateRoomId = ensureOpeningContext(runtime);
            runtime.roomId = runtime.candidateRoomId;
            runtime.suggestions = List.of(
                    "已满足开局人数，可进入房间开局页",
                    "本轮匹配基于规则型平衡机制完成成局"
            );
            return;
        }

        if (runtime.pollCount == 1) {
            runtime.matchStatus = "PENDING_MATCH";
            runtime.status = 0;
            runtime.waitStage = 1;
            runtime.suggestions = List.of(
                    "当前匹配池仍在尝试寻找可开局候选人",
                    "第一阶段优先保证体验质量"
            );
            return;
        }
        if (runtime.pollCount == 2) {
            runtime.matchStatus = "PENDING_MATCH";
            runtime.status = 0;
            runtime.waitStage = 2;
            runtime.fallbackSuggestion = "当前已进入更宽松等待阶段，仍可继续观察或切换相近剧本";
            runtime.suggestions = List.of(
                    "已按等待策略放宽部分软因子",
                    "仍优先补满已有候选局"
            );
            return;
        }
        runtime.matchStatus = "FAILED";
        runtime.status = 3;
        runtime.waitStage = 3;
        runtime.fallbackSuggestion = "当前剧本池人数不足，建议切换到可验证成功样例或返回大厅重新入队";
        runtime.suggestions = List.of(
                "切换到可验证成功样例",
                "返回大厅重新选择剧本"
        );
    }

    private Long ensureOpeningContext(MatchTicketRuntime runtime) {
        if (runtime.candidateRoomId != null && openingContextMap.containsKey(runtime.candidateRoomId)) {
            return runtime.candidateRoomId;
        }

        DemoScript script = requireScript(runtime.scriptId);
        long roomId = roomIdSequence.incrementAndGet();
        long sessionId = sessionIdSequence.incrementAndGet();

        OpeningContextVO openingContext = new OpeningContextVO();
        openingContext.setRoomId(roomId);
        openingContext.setSessionId(sessionId);
        openingContext.setScriptId(script.scriptId());
        openingContext.setRoomStatus("PREPARING");
        openingContext.setRoleNames(List.of("巡城录事"));
        openingContext.setOpeningNarrative("匹配已完成，玩家将以“巡城录事”身份进入夜巡开局，先从更夫的口供和木牌线索开始调查。");
        openingContext.setCurrentStageId(STAGE_OPENING);
        openingContext.setAssignedRole(buildAssignedRole());
        openingContext.setVisibleClues(List.of(buildVisibleClue("night-watch-token", "夜巡木牌", "VISIBLE")));
        openingContext.setNpcSummaries(List.of(
                buildNpcSummary(3001L, "更夫", "负责引导玩家进入夜巡线索。"),
                buildNpcSummary(3002L, "掌灯侍女", "会在开局阶段补充第一条人物关系提示。")
        ));
        openingContextMap.put(roomId, openingContext);

        SessionContextVO sessionContext = new SessionContextVO();
        sessionContext.setSessionId(sessionId);
        sessionContext.setRoomId(roomId);
        sessionContext.setScriptId(script.scriptId());
        sessionContext.setSessionVersion(1L);
        sessionContext.setSessionStatus("PLAYING");
        sessionContext.setCurrentStageId(STAGE_OPENING);
        sessionContext.setCurrentStageName("夜巡导入");
        sessionContext.setSelfRole(buildSelfRole());
        sessionContext.setVisibleClues(List.of(buildSessionClue("night-watch-token", "夜巡木牌", "VISIBLE")));
        sessionContext.setAllowedActions(List.of("SPEAK", "INSPECT", "USE_CLUE"));
        sessionContextMap.put(sessionId, sessionContext);

        appendTimeline(
                sessionId,
                "SYSTEM",
                "SYSTEM",
                "房间已进入开局后的首轮调查。"
        );
        sessionContext.setRecentEvents(buildRecentEvents(sessionId));

        SessionSettlementVO settlementVO = new SessionSettlementVO();
        settlementVO.setSessionId(sessionId);
        settlementVO.setRoomId(roomId);
        settlementVO.setEndingType("TO_BE_CONFIRMED");
        settlementVO.setResultSummary("本轮先验证房间、NPC 互动和剧情推进主链路，结算细节待后续补充。");
        settlementVO.setSettledAt(LocalDateTime.now());
        settlementMap.put(sessionId, settlementVO);

        return roomId;
    }

    private OpeningContextVO.AssignedRole buildAssignedRole() {
        OpeningContextVO.AssignedRole assignedRole = new OpeningContextVO.AssignedRole();
        assignedRole.setRoleId(2001L);
        assignedRole.setRoleName("巡城录事");
        return assignedRole;
    }

    private SessionContextVO.SelfRole buildSelfRole() {
        SessionContextVO.SelfRole selfRole = new SessionContextVO.SelfRole();
        selfRole.setRoleId(2001L);
        selfRole.setRoleName("巡城录事");
        return selfRole;
    }

    private OpeningContextVO.VisibleClue buildVisibleClue(String clueId, String title, String status) {
        OpeningContextVO.VisibleClue visibleClue = new OpeningContextVO.VisibleClue();
        visibleClue.setClueId(Long.valueOf(clueId.hashCode()));
        visibleClue.setTitle(title);
        visibleClue.setStatus(status);
        return visibleClue;
    }

    private SessionContextVO.VisibleClue buildSessionClue(String clueId, String title, String status) {
        SessionContextVO.VisibleClue visibleClue = new SessionContextVO.VisibleClue();
        visibleClue.setClueId(clueId);
        visibleClue.setTitle(title);
        visibleClue.setStatus(status);
        return visibleClue;
    }

    private OpeningContextVO.NpcSummary buildNpcSummary(Long npcRoleId, String roleName, String shortIntro) {
        OpeningContextVO.NpcSummary npcSummary = new OpeningContextVO.NpcSummary();
        npcSummary.setNpcRoleId(npcRoleId);
        npcSummary.setRoleName(roleName);
        npcSummary.setShortIntro(shortIntro);
        return npcSummary;
    }

    private SessionTimelineItemVO appendTimeline(Long sessionId, String eventType, String speakerType, String summary) {
        SessionTimelineItemVO itemVO = new SessionTimelineItemVO();
        itemVO.setId(eventIdSequence.incrementAndGet());
        itemVO.setEventType(eventType);
        itemVO.setSpeakerType(speakerType);
        itemVO.setEventSummary(summary);
        itemVO.setCreateTime(LocalDateTime.now());

        List<SessionTimelineItemVO> timeline = new ArrayList<>(sessionTimelineMap.getOrDefault(sessionId, List.of()));
        timeline.add(itemVO);
        sessionTimelineMap.put(sessionId, timeline);
        return itemVO;
    }

    private List<SessionContextVO.RecentEvent> buildRecentEvents(Long sessionId) {
        List<SessionTimelineItemVO> timeline = sessionTimelineMap.getOrDefault(sessionId, List.of());
        int fromIndex = Math.max(0, timeline.size() - 3);
        List<SessionTimelineItemVO> recentTimeline = timeline.subList(fromIndex, timeline.size());

        List<SessionContextVO.RecentEvent> recentEvents = new ArrayList<>();
        for (SessionTimelineItemVO item : recentTimeline) {
            SessionContextVO.RecentEvent event = new SessionContextVO.RecentEvent();
            event.setEventId(String.valueOf(item.getId()));
            event.setSummary(item.getEventSummary());
            event.setOccurredAt(item.getCreateTime());
            recentEvents.add(event);
        }
        return recentEvents;
    }

    private ScriptCardVO toScriptCard(DemoScript script) {
        ScriptCardVO vo = new ScriptCardVO();
        vo.setId(script.scriptId());
        vo.setScriptId(script.scriptId());
        vo.setTitle(script.title());
        vo.setTheme(script.theme());
        vo.setWorldType(script.worldType());
        vo.setPlayerCountMin(script.playerCountMin());
        vo.setPlayerCountMax(script.playerCountMax());
        vo.setExpectedDurationMinutes(script.expectedDurationMinutes());
        vo.setMatchAvailability(script.matchAvailability());
        vo.setPublishStatus(script.matchAvailability() ? "RELEASED" : "OFFLINE");
        vo.setCurrentVersionId(script.scriptId() * 10);
        vo.setUpdateTime(LocalDateTime.now());
        return vo;
    }

    private ScriptDetailVO toScriptDetail(DemoScript script) {
        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(script.scriptId());
        vo.setScriptId(script.scriptId());
        vo.setTitle(script.title());
        vo.setTheme(script.theme());
        vo.setWorldType(script.worldType());
        vo.setSummary(script.summary());
        vo.setPlayerCountMin(script.playerCountMin());
        vo.setPlayerCountMax(script.playerCountMax());
        vo.setExpectedDurationMinutes(script.expectedDurationMinutes());
        vo.setEntryStatus(script.matchAvailability() ? "OPEN" : "UNAVAILABLE");
        vo.setMatchingNotes(script.matchingNotes());
        vo.setStatus(script.matchAvailability() ? 1 : 0);
        vo.setPublishStatus(script.matchAvailability() ? "RELEASED" : "OFFLINE");
        vo.setCurrentVersionId(script.scriptId() * 10);
        return vo;
    }

    private MatchTicketVO toMatchTicket(MatchTicketRuntime runtime) {
        MatchTicketVO vo = new MatchTicketVO();
        vo.setId(runtime.ticketId);
        vo.setTicketId(runtime.ticketId);
        vo.setScriptId(runtime.scriptId);
        vo.setStatus(runtime.status);
        vo.setMatchStatus(runtime.matchStatus);
        vo.setWaitStage(runtime.waitStage);
        vo.setRoomId(runtime.roomId);
        vo.setCandidateRoomId(runtime.candidateRoomId);
        vo.setCurrentCandidateId(runtime.currentCandidateId);
        vo.setEnqueueTime(runtime.enqueueTime);
        vo.setWaitSeconds(Duration.between(runtime.enqueueTime, LocalDateTime.now()).toSeconds());
        vo.setEstimatedWaitSeconds(runtime.estimatedWaitSeconds);
        vo.setFallbackSuggestion(runtime.fallbackSuggestion);
        vo.setLastUpdatedAt(runtime.lastUpdatedAt);
        vo.setCancelledAt(runtime.cancelledAt);
        vo.setSuggestions(runtime.suggestions == null ? List.of() : runtime.suggestions);
        return vo;
    }

    private boolean matchesScript(DemoScript script, ScriptQueryDTO query) {
        if (query == null) {
            return true;
        }
        boolean keywordMatched = isBlank(query.getKeyword())
                || script.title().contains(query.getKeyword())
                || script.summary().contains(query.getKeyword());
        boolean themeMatched = isBlank(query.getTheme()) || Objects.equals(script.theme(), query.getTheme());
        boolean playerCountMatched = query.getPlayerCount() == null
                || (query.getPlayerCount() >= script.playerCountMin() && query.getPlayerCount() <= script.playerCountMax());
        boolean durationMatched = isBlank(query.getDurationLevel()) || matchesDurationLevel(script, query.getDurationLevel());
        return keywordMatched && themeMatched && playerCountMatched && durationMatched;
    }

    private boolean matchesDurationLevel(DemoScript script, String durationLevel) {
        return switch (durationLevel.toUpperCase()) {
            case "SHORT" -> script.expectedDurationMinutes() <= 90;
            case "MEDIUM" -> script.expectedDurationMinutes() > 90 && script.expectedDurationMinutes() <= 150;
            case "LONG" -> script.expectedDurationMinutes() > 150;
            default -> true;
        };
    }

    private List<String> buildInitialSuggestions(DemoScript script) {
        if ("FAILURE".equals(script.matchScenario())) {
            return List.of("当前剧本更容易触发失败回退演示", "可观察等待阶段如何逐步升级");
        }
        return List.of("当前剧本适合验证成功成局主链路", "预计会经历排队、候选成局和正式成局三个阶段");
    }

    private boolean isTerminalStatus(String matchStatus) {
        return List.of("MATCHED", "FAILED", "CANCELLED").contains(matchStatus);
    }

    private String normalizeClientRequestId(String clientRequestId) {
        return isBlank(clientRequestId) ? null : clientRequestId.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String firstNonBlank(String first, String second) {
        if (!isBlank(first)) {
            return first;
        }
        return second;
    }

    private String firstNonBlank(String first, String second, String fallback) {
        String value = firstNonBlank(first, second);
        return isBlank(value) ? fallback : value;
    }

    private <T> Page<T> pageRecords(List<T> records, PageQuery query) {
        long pageNum = query == null ? 1L : query.getPageNum();
        long pageSize = query == null ? 10L : query.getPageSize();
        int fromIndex = (int) Math.max(0, (pageNum - 1) * pageSize);
        int toIndex = (int) Math.min(records.size(), fromIndex + pageSize);
        List<T> pageRecords = fromIndex >= records.size()
                ? List.of()
                : new ArrayList<>(records.subList(fromIndex, toIndex));
        return new Page<>(pageRecords, pageNum, pageSize, records.size());
    }

    private record DemoScript(
            long scriptId,
            String title,
            String theme,
            String worldType,
            String summary,
            int playerCountMin,
            int playerCountMax,
            int expectedDurationMinutes,
            boolean matchAvailability,
            String matchScenario,
            List<String> matchingNotes
    ) {
    }

    private static final class MatchTicketRuntime {
        private long ticketId;
        private long scriptId;
        private int status;
        private String matchStatus;
        private int waitStage;
        private long pollCount;
        private Long roomId;
        private Long candidateRoomId;
        private String currentCandidateId;
        private LocalDateTime enqueueTime;
        private Integer estimatedWaitSeconds;
        private String fallbackSuggestion;
        private LocalDateTime lastUpdatedAt;
        private LocalDateTime cancelledAt;
        private List<String> suggestions;
        private String scenario;
        private boolean allowRelaxation;
        private String experienceLevel;
        private String clientRequestId;
    }
}
