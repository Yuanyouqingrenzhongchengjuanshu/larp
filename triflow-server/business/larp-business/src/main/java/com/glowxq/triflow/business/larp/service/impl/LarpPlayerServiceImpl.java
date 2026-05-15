package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.BaseUserInfo;
import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.common.core.common.exception.common.BusinessException;
import com.glowxq.triflow.business.larp.entity.LarpPlotBranch;
import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import com.glowxq.triflow.business.larp.entity.LarpPlotNode;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpPlotBranchMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotClueMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotNodeMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptRoleMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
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
import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionContextVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionSettlementVO;
import com.glowxq.triflow.business.larp.pojo.vo.SessionTimelineItemVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.LarpPlayerService;
import com.glowxq.triflow.business.larp.service.runtime.LarpRuntimeStateStore;
import com.glowxq.triflow.business.larp.service.runtime.LarpSessionRuntimeSnapshot;
import com.glowxq.common.security.core.util.LoginUtils;
import lombok.extern.slf4j.Slf4j;
import com.mybatisflex.core.paginate.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
@Slf4j
public class LarpPlayerServiceImpl implements LarpPlayerService {

    private static final long SUCCESS_SCRIPT_ID = 1001L;
    private static final long FAILURE_SCRIPT_ID = 1002L;
    private static final long UNAVAILABLE_SCRIPT_ID = 1003L;
    private static final long TWO_PLAYER_SCRIPT_ID = 1004L;
    private static final String STAGE_OPENING = "stage-opening";
    private static final String STAGE_INVESTIGATION = "stage-investigation";
    private static final String STAGE_CONFRONTATION = "stage-confrontation";
    private static final String STAGE_ENDING = "stage-ending";
    private static final String SESSION_STATUS_PLAYING = "PLAYING";
    private static final String SESSION_STATUS_FINISHED = "FINISHED";
    private static final Set<String> ENDED_SESSION_STATUSES = Set.of("FINISHED", "SETTLED", "SETTLING");
    private static final List<String> NPC_RELEVANCE_KEYWORDS = List.of(
            "账房", "账册", "钥匙", "登记", "门角", "掌灯", "灯会", "内院",
            "人物", "情绪", "更夫", "报更", "夜巡", "木牌", "交接", "口供", "三更", "值夜"
    );

    private final AtomicLong ticketIdSequence = new AtomicLong(9000L);
    private final AtomicLong roomIdSequence = new AtomicLong(7000L);
    private final AtomicLong sessionIdSequence = new AtomicLong(8000L);
    private final AtomicLong actionIdSequence = new AtomicLong(6000L);
    private final AtomicLong eventIdSequence = new AtomicLong(5000L);
    private final AtomicLong candidateGroupSequence = new AtomicLong(1L);

    private final LarpInternalAiService larpInternalAiService;
    private LarpRuntimeStateStore runtimeStateStore = LarpRuntimeStateStore.noop();

    @Autowired(required = false)
    private LarpScriptMapper larpScriptMapper;

    @Autowired(required = false)
    private LarpScriptVersionMapper larpScriptVersionMapper;

    @Autowired(required = false)
    private LarpScriptRoleMapper larpScriptRoleMapper;

    @Autowired(required = false)
    private LarpPlotNodeMapper larpPlotNodeMapper;

    @Autowired(required = false)
    private LarpPlotBranchMapper larpPlotBranchMapper;

    @Autowired(required = false)
    private LarpPlotClueMapper larpPlotClueMapper;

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
            ),
            TWO_PLAYER_SCRIPT_ID, new DemoScript(
                    TWO_PLAYER_SCRIPT_ID,
                    "双人对决·夜巡长安",
                    "国风悬疑",
                    "历史演义",
                    "长安夜巡中，两名巡城录事各自掌握不同线索，必须在限定时间内合作破案。适合两人快速匹配体验。",
                    2,
                    2,
                    60,
                    true,
                    "SUCCESS",
                    List.of("2人局，适合快速匹配测试", "双人对决模式")
            )
    );

    private final Map<Long, MatchTicketRuntime> ticketRuntimeMap = new ConcurrentHashMap<>();
    private final Map<String, Long> clientRequestIndex = new ConcurrentHashMap<>();
    private final Map<Long, OpeningContextVO> openingContextMap = new ConcurrentHashMap<>();
    private final Map<Long, SessionContextVO> sessionContextMap = new ConcurrentHashMap<>();
    private final Map<Long, List<SessionTimelineItemVO>> sessionTimelineMap = new ConcurrentHashMap<>();
    private final Map<Long, SessionSettlementVO> settlementMap = new ConcurrentHashMap<>();
    private final Map<Long, List<NpcResponseVO.MemoryWrite>> sessionMemoryMap = new ConcurrentHashMap<>();
    private final Map<Long, RoomRuntime> roomRuntimeMap = new ConcurrentHashMap<>();
    private final Map<Long, Long> sessionRoomIndexMap = new ConcurrentHashMap<>();
    private final Map<String, String> activeCandidateGroupIndex = new ConcurrentHashMap<>();
    private final Set<Long> clearedActiveSessionUsers = ConcurrentHashMap.newKeySet();
    /**
     * Key = "scriptId_minPlayers" (e.g. "101_4"), value = current candidate group.
     * Used to route all matching players to the SAME room.
     */
    private final Map<String, CandidateRoomGroup> candidateRoomGroupMap = new ConcurrentHashMap<>();

    public LarpPlayerServiceImpl() {
        this(new LarpInternalAiServiceImpl(), null, null);
    }

    public LarpPlayerServiceImpl(LarpInternalAiService larpInternalAiService) {
        this(larpInternalAiService, null, null);
    }

    public LarpPlayerServiceImpl(
            LarpInternalAiService larpInternalAiService,
            LarpScriptMapper larpScriptMapper,
            LarpScriptVersionMapper larpScriptVersionMapper) {
        this.larpInternalAiService = larpInternalAiService;
        this.larpScriptMapper = larpScriptMapper;
        this.larpScriptVersionMapper = larpScriptVersionMapper;
    }

    @Autowired(required = false)
    protected void setRuntimeStateStore(LarpRuntimeStateStore runtimeStateStore) {
        if (runtimeStateStore != null) {
            this.runtimeStateStore = runtimeStateStore;
        }
    }

    @Override
    public Page<ScriptCardVO> pageScripts(ScriptQueryDTO query) {
        if (persistenceEnabled()) {
            return pageScriptsFromStorage(query);
        }
        List<ScriptCardVO> allRecords = scripts.values().stream()
                .filter(script -> matchesScript(script, query))
                .sorted(Comparator.comparing(DemoScript::scriptId))
                .map(this::toScriptCard)
                .toList();
        return pageRecords(allRecords, query);
    }

    private boolean persistenceEnabled() {
        return larpScriptMapper != null;
    }

    private Page<ScriptCardVO> pageScriptsFromStorage(ScriptQueryDTO query) {
        String keyword = query == null ? null : query.getKeyword();
        List<LarpScript> allScripts = larpScriptMapper.selectByKeywordAndPublishStatus(keyword, "RELEASED");
        List<ScriptCardVO> allRecords = allScripts.stream()
                .filter(script -> matchesStorageScript(script, query))
                .map(this::toScriptCard)
                .toList();
        return pageRecords(allRecords, query);
    }

    private boolean matchesStorageScript(LarpScript script, ScriptQueryDTO query) {
        if (query == null) {
            return true;
        }
        boolean themeMatched = isBlank(query.getTheme())
                || Objects.equals(script.getTheme(), query.getTheme());
        boolean playerCountMatched = query.getPlayerCount() == null
                || (query.getPlayerCount() >= script.getPlayerCountMin()
                    && query.getPlayerCount() <= script.getPlayerCountMax());
        boolean durationMatched = isBlank(query.getDurationLevel())
                || matchesStorageDurationLevel(script, query.getDurationLevel());
        return themeMatched && playerCountMatched && durationMatched;
    }

    private boolean matchesStorageDurationLevel(LarpScript script, String durationLevel) {
        int minutes = script.getExpectedDurationMinutes() != null ? script.getExpectedDurationMinutes() : 120;
        return switch (durationLevel.toUpperCase()) {
            case "SHORT" -> minutes <= 90;
            case "MEDIUM" -> minutes > 90 && minutes <= 150;
            case "LONG" -> minutes > 150;
            default -> true;
        };
    }

    @Override
    public ScriptDetailVO getScriptDetail(Long scriptId) {
        if (persistenceEnabled()) {
            return getScriptDetailFromStorage(scriptId);
        }
        return toScriptDetail(requireScript(scriptId));
    }

    private ScriptDetailVO getScriptDetailFromStorage(Long scriptId) {
        LarpScript script = larpScriptMapper.selectOneById(scriptId);
        if (script == null) {
            throw new BusinessException("剧本不存在");
        }
        if (!"RELEASED".equalsIgnoreCase(script.getPublishStatus())) {
            throw new BusinessException("剧本不存在或尚未开放");
        }
        return toScriptDetail(script);
    }

    private ScriptDetailVO toScriptDetail(LarpScript script) {
        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(script.getId());
        vo.setScriptId(script.getId());
        vo.setTitle(script.getTitle());
        vo.setTheme(script.getTheme());
        vo.setWorldType(script.getWorldType());
        vo.setSummary(script.getSummary());
        vo.setPlayerCountMin(script.getPlayerCountMin());
        vo.setPlayerCountMax(script.getPlayerCountMax());
        vo.setExpectedDurationMinutes(script.getExpectedDurationMinutes());
        boolean isReleased = "RELEASED".equalsIgnoreCase(script.getPublishStatus());
        vo.setEntryStatus(isReleased ? "OPEN" : "UNAVAILABLE");
        vo.setStatus(isReleased ? 1 : 0);
        vo.setPublishStatus(firstNonBlank(script.getPublishStatus(), "DRAFT"));
        vo.setCurrentVersionId(script.getCurrentVersionId());
        return vo;
    }

    @Override
    public MatchTicketVO createMatchTicket(MatchTicketCreateDTO dto) {
        String clientRequestId = normalizeClientRequestId(dto.getClientRequestId());
        if (clientRequestId != null && clientRequestIndex.containsKey(clientRequestId)) {
            return toMatchTicket(ticketRuntimeMap.get(clientRequestIndex.get(clientRequestId)));
        }

        BaseUserInfo currentUser = currentUserInfo();
        Long playerUserId = currentUser != null && currentUser.getId() != null
                ? currentUser.getId()
                : currentUserId();
        MatchTicketRuntime reusableTicket = findReusableActiveTicket(playerUserId, dto.getScriptId());
        if (reusableTicket != null) {
            if (clientRequestId != null) {
                clientRequestIndex.put(clientRequestId, reusableTicket.ticketId);
            }
            return toMatchTicket(reusableTicket);
        }
        MatchTicketRuntime blockingTicket = findBlockingActiveTicket(playerUserId, dto.getScriptId());
        if (blockingTicket != null) {
            throw new BusinessException("当前已有进行中的匹配，请先取消当前匹配后再开始新的剧本");
        }

        long ticketId = ticketIdSequence.incrementAndGet();
        MatchTicketRuntime runtime = new MatchTicketRuntime();
        runtime.ticketId = ticketId;
        runtime.matchStatus = "PENDING_MATCH";
        runtime.waitStage = 1;
        runtime.enqueueTime = LocalDateTime.now();
        runtime.lastUpdatedAt = runtime.enqueueTime;
        runtime.allowRelaxation = !Boolean.FALSE.equals(dto.getAllowRelaxation());
        runtime.clientRequestId = clientRequestId;
        runtime.experienceLevel = dto.getExperienceLevel();
        runtime.interestTags = normalizeTags(dto.getInterestTags());
        runtime.gamePreferences = normalizeTags(dto.getGamePreferences());
        runtime.preferredRoleTags = normalizeTags(dto.getPreferredRoleTags());
        runtime.teamMode = firstNonBlank(dto.getTeamMode());
        runtime.maxWaitSeconds = dto.getMaxWaitSeconds();
        runtime.playerUserId = playerUserId;
        runtime.playerDisplayName = currentUser == null
                ? "玩家" + ticketId
                : firstNonBlank(currentUser.getName(), currentUser.getNickname(), currentUser.getUsername(), "玩家" + ticketId);
        runtime.playerAvatar = currentUser == null ? "" : firstNonBlank(currentUser.getAvatar());

        if (persistenceEnabled()) {
            LarpScript script = larpScriptMapper.selectOneById(dto.getScriptId());
            if (script == null) {
                throw new BusinessException("剧本不存在");
            }
            boolean isReleased = "RELEASED".equalsIgnoreCase(script.getPublishStatus());
            if (!isReleased) {
                throw new BusinessException("剧本当前不可进入匹配");
            }
            runtime.scriptId = script.getId();
            runtime.scriptTitle = script.getTitle();
            runtime.theme = script.getTheme();
            runtime.worldType = script.getWorldType();
            runtime.scenario = "SUCCESS";
            runtime.playerCountMin = script.getPlayerCountMin() != null ? script.getPlayerCountMin() : 4;
            runtime.playerCountMax = script.getPlayerCountMax() != null ? script.getPlayerCountMax() : 6;
            runtime.estimatedWaitSeconds = capEstimatedWaitSeconds(
                    script.getPlayerCountMin() != null && script.getPlayerCountMin() <= 2 ? 4 : 18,
                    runtime.maxWaitSeconds
            );
            runtime.suggestions = List.of("当前剧本适合验证匹配主链路", "预计会经历排队、候选成局和正式成局三个阶段");
        } else {
            DemoScript script = requireScript(dto.getScriptId());
            if (!script.matchAvailability()) {
                throw new BusinessException("剧本当前不可进入匹配");
            }
            runtime.scriptId = script.scriptId();
            runtime.scriptTitle = script.title();
            runtime.theme = script.theme();
            runtime.worldType = script.worldType();
            runtime.playerCountMin = script.playerCountMin();
            runtime.playerCountMax = script.playerCountMax();
            runtime.scenario = script.matchScenario();
            runtime.estimatedWaitSeconds = capEstimatedWaitSeconds(
                    "FAILURE".equals(script.matchScenario()) ? 60 : script.playerCountMin() <= 2 ? 4 : 18,
                    runtime.maxWaitSeconds
            );
            runtime.suggestions = buildInitialSuggestions(script);
        }
        runtime.matchPoolKey = buildMatchPoolKey(runtime);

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
        cancelTicketRuntime(runtime, "已退出当前匹配", "当前匹配已取消，可返回大厅重新入队");
        return toMatchTicket(runtime);
    }

    @Override
    public OpeningContextVO getOpeningContext(Long roomId) {
        restoreRoomStateIfAbsent(roomId);
        RoomRuntime roomRuntime = roomRuntimeMap.get(roomId);
        if (roomRuntime != null) {
            return buildOpeningContextForViewer(roomRuntime, currentUserId());
        }
        OpeningContextVO vo = openingContextMap.get(roomId);
        if (vo == null) {
            throw new BusinessException("房间不存在或尚未完成成局");
        }
        return vo;
    }

    @Override
    public PlayerActiveSessionVO getActiveSession() {
        Long userId = currentUserId();
        if (userId == null || clearedActiveSessionUsers.contains(userId)) {
            return null;
        }
        Optional<PlayerActiveSessionVO> stored = findStoredActiveSession(userId);
        if (stored.isEmpty()) {
            return buildActiveSessionFromRuntime(userId);
        }
        PlayerActiveSessionVO activeSession = stored.get();
        restoreSessionStateIfAbsent(activeSession.getSessionId());
        SessionContextVO session = sessionContextMap.get(activeSession.getSessionId());
        if (session == null) {
            clearStoredActiveSession(userId);
            return buildActiveSessionFromRuntime(userId);
        }
        if (isEndedSession(session)) {
            clearStoredActiveSession(userId);
            clearedActiveSessionUsers.add(userId);
            return null;
        }
        activeSession.setRoomId(session.getRoomId());
        activeSession.setScriptId(session.getScriptId());
        activeSession.setSessionStatus(session.getSessionStatus());
        activeSession.setCurrentStageId(session.getCurrentStageId());
        activeSession.setCurrentStageName(session.getCurrentStageName());
        activeSession.setLastActiveAt(LocalDateTime.now());
        saveStoredActiveSession(userId, activeSession);
        return activeSession;
    }

    @Override
    public void clearActiveSession() {
        Long userId = currentUserId();
        if (userId != null) {
            clearedActiveSessionUsers.add(userId);
            clearStoredActiveSession(userId);
        }
    }

    @Override
    public SessionContextVO getSessionContext(Long sessionId) {
        SessionContextVO baseSession = requireSession(sessionId);
        baseSession.setRecentEvents(buildRecentEvents(sessionId));

        RoomRuntime roomRuntime = roomRuntimeMap.get(sessionRoomIndexMap.get(sessionId));
        if (roomRuntime != null) {
            return buildSessionContextForViewer(roomRuntime, baseSession, currentUserId());
        }
        return baseSession;
    }

    @Override
    public NpcResponseVO submitAction(Long sessionId, SessionActionCreateDTO dto) {
        SessionContextVO session = requireSession(sessionId);
        validateAction(session, dto);

        RoomRuntime roomRuntime = requireRoomRuntimeBySession(sessionId);
        PlayerSeatAssignment actorAssignment = resolvePlayerAssignment(roomRuntime, currentUserId(), dto.getActorId());
        RoleProfile actorRole = resolvePlayerRole(roomRuntime, currentUserId(), dto.getActorId());
        appendTimeline(
                sessionId,
                "PLAYER_ACTION",
                "PLAYER",
                dto.getContent(),
                actorAssignment == null ? null : actorAssignment.userId,
                actorRole == null ? null : actorRole.roleId,
                actorAssignment == null ? firstNonBlank(actorRole == null ? null : actorRole.roleName, "玩家") : actorAssignment.displayName,
                actorRole == null ? "" : actorRole.roleName,
                actorAssignment == null ? "" : actorAssignment.avatar
        );

        NpcResponseVO aiResponse = buildSilentNpcResponse(dto);
        ConsistencyCheckVO consistencyCheck = null;
        if (shouldTriggerNpcReply(roomRuntime, dto)) {
            NpcRespondRequestDTO requestDTO = buildNpcRespondRequest(session, roomRuntime, actorRole, dto);
            aiResponse = larpInternalAiService.npcRespond(requestDTO);
            consistencyCheck = larpInternalAiService.checkConsistency(
                    buildConsistencyCheck(session, roomRuntime, aiResponse.getReplyText())
            );
        }

        long actionId = actionIdSequence.incrementAndGet();
        String previousStageId = session.getCurrentStageId();
        String previousStageName = session.getCurrentStageName();
        String currentStageId = previousStageId;
        String currentStageName = session.getCurrentStageName();
        String selectedNextNodeCode = null;

        List<NpcResponseVO.ClueUpdate> clueUpdates = new ArrayList<>();
        PlotBranchDecision branchDecision = resolvePlayerBranchDecision(session, roomRuntime, dto);
        if (branchDecision != null) {
            currentStageId = branchDecision.toStageId();
            currentStageName = branchDecision.toStageName();
            selectedNextNodeCode = branchDecision.toNodeCode();
            clueUpdates.addAll(discoverStageClues(session, roomRuntime, currentStageId));
        } else if (shouldAdvanceToInvestigation(session, dto, aiResponse)) {
            currentStageId = STAGE_INVESTIGATION;
            currentStageName = roomRuntime.resolveStageName(STAGE_INVESTIGATION, "调查追问");
            clueUpdates.addAll(discoverStageClues(session, roomRuntime, STAGE_INVESTIGATION));
        } else if (shouldAdvanceToConfrontation(session, dto, aiResponse)) {
            currentStageId = STAGE_CONFRONTATION;
            currentStageName = roomRuntime.resolveStageName(STAGE_CONFRONTATION, "祠堂对质");
            clueUpdates.addAll(discoverStageClues(session, roomRuntime, STAGE_CONFRONTATION));
        }

        session.setSessionVersion(session.getSessionVersion() + 1);
        session.setCurrentStageId(currentStageId);
        session.setCurrentStageName(currentStageName);
        roomRuntime.currentStageId = currentStageId;
        roomRuntime.currentStageName = currentStageName;
        boolean settlementReady = Objects.equals(STAGE_CONFRONTATION, currentStageId)
                || Objects.equals(STAGE_ENDING, currentStageId);
        if (settlementReady) {
            session.setSessionStatus(SESSION_STATUS_FINISHED);
        }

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
        response.setNextNodeCode(firstNonBlank(selectedNextNodeCode, aiResponse.getNextNodeCode()));
        response.setNpcReplies(aiResponse.getNpcReplies() == null ? List.of() : aiResponse.getNpcReplies());
        response.setSceneAction(aiResponse.getSceneAction());
        response.setClueUpdates(clueUpdates);
        response.setMemoryWrites(memoryWrites);
        response.setSettlementReady(settlementReady);
        response.setRiskLevel(aiResponse.getRiskLevel());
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
                    "剧情已从 " + firstNonBlank(previousStageName, previousStageId)
                            + "(" + previousStageId + ")"
                            + " 推进到 " + firstNonBlank(currentStageName, currentStageId)
                            + "(" + currentStageId + ")"
            );
        }
        if (consistencyCheck != null && Boolean.FALSE.equals(consistencyCheck.getPassed())) {
            response.setRiskLevel(firstNonBlank(consistencyCheck.getRiskFlag(), response.getRiskLevel()));
            response.setRiskNotice(String.join("；", consistencyCheck.getWarnings()));
        }
        if (settlementReady) {
            appendTimeline(
                    sessionId,
                    "SYSTEM",
                    "SYSTEM",
                    "本局已达成终局条件，系统将进入结算。"
            );
        }

        session.setRecentEvents(buildRecentEvents(sessionId));
        settlementMap.put(sessionId, buildSessionSettlement(roomRuntime));
        persistSessionState(roomRuntime, session);
        return response;
    }

    @Override
    public Page<SessionTimelineItemVO> pageTimeline(Long sessionId, SessionTimelineQueryDTO query) {
        requireSession(sessionId);
        List<SessionTimelineItemVO> timeline = new ArrayList<>(sessionTimelineMap.getOrDefault(sessionId, List.of()));
        if (query != null && !isBlank(query.getEventType())) {
            timeline = timeline.stream()
                    .filter(item -> Objects.equals(query.getEventType(), item.getEventType()))
                    .toList();
        }
        return pageLatestRecords(timeline, query);
    }

    @Override
    public SessionSettlementVO getSettlement(Long sessionId) {
        restoreSessionStateIfAbsent(sessionId);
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
        if (!Objects.equals(SESSION_STATUS_PLAYING, session.getSessionStatus())) {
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

    private ConsistencyCheckRequestDTO buildConsistencyCheck(
            SessionContextVO session,
            RoomRuntime roomRuntime,
            String replyText
    ) {
        ConsistencyCheckRequestDTO dto = new ConsistencyCheckRequestDTO();
        dto.setSessionId(session.getSessionId());
        dto.setCandidateReply(replyText);
        Map<String, Object> hardState = new LinkedHashMap<>();
        hardState.put("currentStageId", session.getCurrentStageId());
        hardState.put("sessionStatus", session.getSessionStatus());
        hardState.put("hiddenClueNames", List.of());
        dto.setHardState(hardState);
        dto.setVisibleClues(buildVisibleCluePayload(session.getVisibleClues()));
        dto.setBranchState(buildBranchState(roomRuntime, session.getCurrentStageId(), session.getCurrentStageName()));
        dto.setCheckMode("PRE_RETURN");
        dto.setStrictMode(Boolean.TRUE);
        return dto;
    }

    private List<Map<String, Object>> buildVisibleCluePayload(List<SessionContextVO.VisibleClue> visibleClues) {
        if (visibleClues == null || visibleClues.isEmpty()) {
            return List.of();
        }
        return visibleClues.stream().map(clue -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("clueId", clue.getClueId());
            item.put("title", clue.getTitle());
            item.put("name", clue.getTitle());
            item.put("status", clue.getStatus());
            return item;
        }).toList();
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
        String actionType = firstNonBlank(dto.getActionType(), "SPEAK");
        if ("INSPECT".equalsIgnoreCase(actionType) || "USE_CLUE".equalsIgnoreCase(actionType)) {
            return true;
        }
        return content.contains("木牌")
                || content.contains("血")
                || content.contains("更夫")
                || content.contains("账房")
                || (aiResponse.getNextNodeId() != null && aiResponse.getNextNodeId() > 1L);
    }

    private boolean shouldAdvanceToConfrontation(
            SessionContextVO session,
            SessionActionCreateDTO dto,
            NpcResponseVO aiResponse
    ) {
        if (!Objects.equals(STAGE_INVESTIGATION, session.getCurrentStageId())) {
            return false;
        }
        if (!hasConfrontationEvidence(session)) {
            return false;
        }
        String content = firstNonBlank(dto == null ? null : dto.getContent());
        String actionType = firstNonBlank(dto == null ? null : dto.getActionType(), "SPEAK");
        if ("USE_CLUE".equalsIgnoreCase(actionType) && containsConfrontationHint(content)) {
            return true;
        }
        return containsConfrontationHint(content)
                || (aiResponse.getNextNodeId() != null && aiResponse.getNextNodeId() > 2L);
    }

    private PlotBranchDecision resolvePlayerBranchDecision(
            SessionContextVO session,
            RoomRuntime roomRuntime,
            SessionActionCreateDTO dto
    ) {
        if (session == null || roomRuntime == null || roomRuntime.plotRuntime == null || dto == null) {
            return null;
        }
        List<PlotBranchRuntime> outgoingBranches = roomRuntime.plotRuntime.branchesFrom(session.getCurrentStageId());
        if (outgoingBranches.isEmpty()) {
            return null;
        }

        String content = firstNonBlank(dto.getContent());
        PlotBranchRuntime bestBranch = null;
        int bestScore = 0;
        for (PlotBranchRuntime branch : outgoingBranches) {
            int score = scoreBranchChoice(content, branch);
            if (score > bestScore) {
                bestScore = score;
                bestBranch = branch;
            }
        }
        if (bestBranch == null || bestScore <= 0) {
            return null;
        }

        PlotStageRuntime targetStage = roomRuntime.plotRuntime.stageForNodeCode(bestBranch.toNodeCode());
        String targetStageId = targetStage == null ? STAGE_ENDING : targetStage.runtimeStageId();
        String targetStageName = targetStage == null
                ? firstNonBlank(bestBranch.branchTitle(), bestBranch.toNodeCode(), "剧情分支")
                : targetStage.stageName();
        return new PlotBranchDecision(targetStageId, targetStageName, bestBranch.toNodeCode(), bestBranch.branchTitle());
    }

    private int scoreBranchChoice(String content, PlotBranchRuntime branch) {
        if (isBlank(content) || branch == null) {
            return 0;
        }
        return scoreTextChoice(content, branch.triggerRule()) * 3
                + scoreTextChoice(content, branch.branchTitle()) * 2
                + scoreTextChoice(content, branch.toNodeCode());
    }

    private int scoreTextChoice(String content, String candidateText) {
        String candidate = firstNonBlank(candidateText);
        if (candidate.isBlank()) {
            return 0;
        }
        if (content.contains(candidate)) {
            return 100 + candidate.length();
        }
        int score = 0;
        for (String token : candidate.split("[，。；、,;\\s]+")) {
            String normalized = firstNonBlank(token);
            if (normalized.length() >= 2 && content.contains(normalized)) {
                score += normalized.length();
            }
        }
        return score;
    }

    private boolean hasConfrontationEvidence(SessionContextVO session) {
        if (session == null || session.getVisibleClues() == null || session.getVisibleClues().isEmpty()) {
            return false;
        }
        boolean hasLegacyLedgerClue = session.getVisibleClues().stream()
                .filter(Objects::nonNull)
                .anyMatch(clue -> Objects.equals("ledger-corner", clue.getClueId()));
        if (hasLegacyLedgerClue) {
            return true;
        }
        long evidenceCount = session.getVisibleClues().stream()
                .filter(Objects::nonNull)
                .filter(this::isConfrontationEvidenceClue)
                .count();
        return evidenceCount >= 2;
    }

    private boolean isConfrontationEvidenceClue(SessionContextVO.VisibleClue clue) {
        String clueId = firstNonBlank(clue.getClueId()).toLowerCase(Locale.ROOT);
        String title = firstNonBlank(clue.getTitle());
        String combined = clueId + " " + title;
        return combined.contains("ledger")
                || combined.contains("contract")
                || combined.contains("testimony")
                || combined.contains("lamp")
                || combined.contains("calming")
                || title.contains("账册")
                || title.contains("旧契")
                || title.contains("残页")
                || title.contains("三更")
                || title.contains("口供")
                || title.contains("灯牌")
                || title.contains("安神");
    }

    private List<NpcResponseVO.ClueUpdate> discoverStageClues(
            SessionContextVO session,
            RoomRuntime roomRuntime,
            String runtimeStageId
    ) {
        List<PlotClueRuntime> stageClues = roomRuntime.plotRuntime.cluesFor(runtimeStageId);
        if (stageClues.isEmpty()) {
            if (Objects.equals(runtimeStageId, STAGE_INVESTIGATION)) {
                return List.of(discoverFallbackLedgerClue(session));
            }
            return List.of();
        }
        List<SessionContextVO.VisibleClue> updatedClues = new ArrayList<>(session.getVisibleClues());
        List<NpcResponseVO.ClueUpdate> updates = new ArrayList<>();
        for (PlotClueRuntime stageClue : stageClues) {
            boolean exists = updatedClues.stream()
                    .anyMatch(clue -> Objects.equals(stageClue.clueId, clue.getClueId()));
            if (exists) {
                continue;
            }
            SessionContextVO.VisibleClue visibleClue = new SessionContextVO.VisibleClue();
            visibleClue.setClueId(stageClue.clueId);
            visibleClue.setTitle(stageClue.title);
            visibleClue.setStatus("DISCOVERED");
            updatedClues.add(visibleClue);

            NpcResponseVO.ClueUpdate clueUpdate = new NpcResponseVO.ClueUpdate();
            clueUpdate.setClueId(stageClue.clueId);
            clueUpdate.setTitle(stageClue.title);
            clueUpdate.setStatus("DISCOVERED");
            updates.add(clueUpdate);

            appendTimeline(
                    session.getSessionId(),
                    "CLUE_UPDATE",
                    "SYSTEM",
                    "新线索已入局：" + stageClue.title
            );
        }
        session.setVisibleClues(updatedClues);
        return updates;
    }

    private NpcResponseVO.ClueUpdate discoverFallbackLedgerClue(SessionContextVO session) {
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

    private SessionSettlementVO buildSessionSettlement(RoomRuntime roomRuntime) {
        boolean settled = Objects.equals(STAGE_CONFRONTATION, roomRuntime.currentStageId)
                || Objects.equals(STAGE_ENDING, roomRuntime.currentStageId);
        SettlementProfile settlementProfile = resolveSettlementProfile(roomRuntime);

        SessionSettlementVO settlementVO = new SessionSettlementVO();
        settlementVO.setSessionId(roomRuntime.sessionId);
        settlementVO.setRoomId(roomRuntime.roomId);
        settlementVO.setEndingType(resolveEndingType(settled, settlementProfile));
        settlementVO.setResultSummary(resolveSettlementSummary(settled, settlementProfile));
        settlementVO.setSettledAt(LocalDateTime.now());
        settlementVO.setCampResult(buildCampResults(settled, settlementProfile));
        settlementVO.setRoleOutcome(buildRoleOutcomes(roomRuntime.playerRoles, settled, settlementProfile));
        settlementVO.setPlayerFeedback(buildPlayerFeedbackTemplate());
        return settlementVO;
    }

    private SettlementProfile resolveSettlementProfile(RoomRuntime roomRuntime) {
        if (isNightWatchSample(roomRuntime)) {
            return SettlementProfile.NIGHT_WATCH;
        }
        if (isLampContractSample(roomRuntime)) {
            return SettlementProfile.LAMP_CONTRACT;
        }
        return SettlementProfile.GENERIC;
    }

    private boolean isNightWatchSample(RoomRuntime roomRuntime) {
        if (roomRuntime == null) {
            return false;
        }
        if (roomRuntime.scriptId == SUCCESS_SCRIPT_ID) {
            return true;
        }

        Set<String> roleNames = roomRuntime.playerRoles == null
                ? Set.of()
                : roomRuntime.playerRoles.stream()
                        .map(role -> firstNonBlank(role.roleName))
                        .filter(name -> !name.isBlank())
                        .collect(java.util.stream.Collectors.toSet());

        return roleNames.containsAll(Set.of("裴砚书", "沈观澜", "谢清词", "陆沉舟"));
    }

    private boolean isLampContractSample(RoomRuntime roomRuntime) {
        Set<String> roleNames = playerRoleNames(roomRuntime);
        return roleNames.containsAll(Set.of("沈砚", "陆青瓷", "韩知微"));
    }

    private Set<String> playerRoleNames(RoomRuntime roomRuntime) {
        if (roomRuntime == null || roomRuntime.playerRoles == null) {
            return Set.of();
        }
        return roomRuntime.playerRoles.stream()
                .map(role -> firstNonBlank(role.roleName))
                .filter(name -> !name.isBlank())
                .collect(java.util.stream.Collectors.toSet());
    }

    private String resolveEndingType(boolean settled, SettlementProfile settlementProfile) {
        if (!settled) {
            return settlementProfile == SettlementProfile.GENERIC ? "待收束" : "对质待完成";
        }
        return settlementProfile == SettlementProfile.GENERIC ? "流程收束" : "真相成立";
    }

    private String resolveSettlementSummary(boolean settled, SettlementProfile settlementProfile) {
        return switch (settlementProfile) {
            case NIGHT_WATCH -> settled
                    ? "夜巡木牌、值夜册残页与涂改登记已经形成闭环，祠堂对质完成后真相成立。"
                    : "当前仍处于夜巡调查阶段，需补足账册、登记与口供链后进入祠堂对质。";
            case LAMP_CONTRACT -> settled
                    ? "错置灯牌、账册撕痕、旧契残页与三更口供已经形成闭环，陆青瓷藏契灭证的动机成立。"
                    : "当前仍处于灯影巷调查阶段，需公开旧契残页并把三更口供与账册撕痕合并对质。";
            case GENERIC -> settled
                    ? "当前房间已经完成最小剧情收束，可继续查看角色结果与反馈出口。"
                    : "当前房间仍处于流程演示阶段，结算细节待进入正式收束后确认。";
        };
    }

    private List<SessionSettlementVO.CampResult> buildCampResults(boolean settled, SettlementProfile settlementProfile) {
        if (settlementProfile == SettlementProfile.GENERIC) {
            return buildGenericCampResults(settled);
        }
        if (settlementProfile == SettlementProfile.LAMP_CONTRACT) {
            return buildLampContractCampResults(settled);
        }
        return buildNightWatchCampResults(settled);
    }

    private List<SessionSettlementVO.CampResult> buildNightWatchCampResults(boolean settled) {
        List<SessionSettlementVO.CampResult> results = new ArrayList<>();
        results.add(buildCampResult(
                "查明真相阵营",
                settled ? "胜利" : "待判定",
                settled
                        ? "夜巡木牌、账册残页与更房口供形成闭环，终局指认成立。"
                        : "仍需在祠堂对质中公开关键线索并完成最终指认。"
        ));
        results.add(buildCampResult(
                "灭证保身阵营",
                settled ? "失败" : "待判定",
                settled
                        ? "涂改出入登记与灭证动机已经暴露，无法继续遮掩责任链。"
                        : "若能拖延对质或打散线索闭环，仍有机会扭转结局。"
        ));
        return results;
    }

    private List<SessionSettlementVO.CampResult> buildLampContractCampResults(boolean settled) {
        List<SessionSettlementVO.CampResult> results = new ArrayList<>();
        results.add(buildCampResult(
                "查明真相阵营",
                settled ? "胜利" : "待判定",
                settled
                        ? "旧契残页、三更口供与账册撕痕互相印证，藏契灭证链条成立。"
                        : "仍需把旧契残页、三更口供和账册撕痕放在同一轮对质中公开。"
        ));
        results.add(buildCampResult(
                "灭证保身阵营",
                settled ? "失败" : "待判定",
                settled
                        ? "陆青瓷拖延调查和转移视线的策略被拆穿，旧契无法继续隐匿。"
                        : "若能把调查重新拖回货款纠纷，仍有机会避免旧契完整公开。"
        ));
        return results;
    }

    private SessionSettlementVO.CampResult buildCampResult(String campName, String result, String summary) {
        SessionSettlementVO.CampResult campResult = new SessionSettlementVO.CampResult();
        campResult.setCampName(campName);
        campResult.setResult(result);
        campResult.setSummary(summary);
        return campResult;
    }

    private List<SessionSettlementVO.CampResult> buildGenericCampResults(boolean settled) {
        return List.of(buildCampResult(
                "待确认阵营",
                settled ? "已收束" : "待判定",
                settled ? "当前样例已完成流程收束，但尚未配置正式阵营结算。" : "当前样例尚未配置正式阵营结算。"
        ));
    }

    private List<SessionSettlementVO.RoleOutcome> buildRoleOutcomes(
            List<RoleProfile> playerRoles,
            boolean settled,
            SettlementProfile settlementProfile
    ) {
        return playerRoles.stream()
                .map(role -> buildRoleOutcome(role, settled, settlementProfile))
                .toList();
    }

    private SessionSettlementVO.RoleOutcome buildRoleOutcome(
            RoleProfile roleProfile,
            boolean settled,
            SettlementProfile settlementProfile
    ) {
        SessionSettlementVO.RoleOutcome roleOutcome = new SessionSettlementVO.RoleOutcome();
        roleOutcome.setRoleId(roleProfile.roleId);
        roleOutcome.setRoleName(roleProfile.roleName);
        roleOutcome.setCamp(roleProfile.camp);

        if (!settled) {
            roleOutcome.setResult("待判定");
            roleOutcome.setSummary("当前角色仍在调查推进中，需完成祠堂对质后才能判定个人目标。");
            return roleOutcome;
        }
        if (settlementProfile == SettlementProfile.GENERIC) {
            roleOutcome.setResult("已收束");
            roleOutcome.setSummary("当前样例已完成最小流程收束，正式角色目标结算仍待补充。");
            return roleOutcome;
        }
        if (settlementProfile == SettlementProfile.LAMP_CONTRACT) {
            return buildLampContractRoleOutcome(roleProfile, roleOutcome);
        }

        switch (firstNonBlank(roleProfile.roleName)) {
            case "裴砚书" -> {
                roleOutcome.setResult("达成");
                roleOutcome.setSummary("成功公开值夜册残页，补足了账册被调换的关键证据。");
            }
            case "沈观澜" -> {
                roleOutcome.setResult("达成");
                roleOutcome.setSummary("完成夜巡时间线复盘，让更房口供冲突得以成立。");
            }
            case "谢清词" -> {
                roleOutcome.setResult("未达成");
                roleOutcome.setSummary("灭证链条在祠堂对质中暴露，未能继续掩盖涂改登记的事实。");
            }
            case "陆沉舟" -> {
                roleOutcome.setResult("达成");
                roleOutcome.setSummary("确认封签被重贴，帮助玩家锁定账册物证的真实性。");
            }
            default -> {
                roleOutcome.setResult("待确认");
                roleOutcome.setSummary("该角色结果仍需结合终局站队与关键线索公开情况补充。");
            }
        }
        return roleOutcome;
    }

    private SessionSettlementVO.RoleOutcome buildLampContractRoleOutcome(
            RoleProfile roleProfile,
            SessionSettlementVO.RoleOutcome roleOutcome
    ) {
        switch (firstNonBlank(roleProfile.roleName)) {
            case "沈砚" -> {
                roleOutcome.setCamp("查明真相阵营");
                roleOutcome.setResult("达成");
                roleOutcome.setSummary("串联账册撕痕、旧契残页与三更口供，证明掌柜死前确有第二人接触旧契。");
            }
            case "陆青瓷" -> {
                roleOutcome.setCamp("灭证保身阵营");
                roleOutcome.setResult("未达成");
                roleOutcome.setSummary("藏起旧契并把调查导向货款纠纷的意图被公开，灭证保身失败。");
            }
            case "韩知微" -> {
                roleOutcome.setCamp("查明真相阵营");
                roleOutcome.setResult("达成");
                roleOutcome.setSummary("证明掌柜死因异常，同时避免把安神散药包误当成唯一罪证。");
            }
            default -> {
                roleOutcome.setResult("待确认");
                roleOutcome.setSummary("该角色结果仍需结合终局站队与关键线索公开情况补充。");
            }
        }
        return roleOutcome;
    }

    private SessionSettlementVO.PlayerFeedback buildPlayerFeedbackTemplate() {
        SessionSettlementVO.PlayerFeedback playerFeedback = new SessionSettlementVO.PlayerFeedback();
        playerFeedback.setTitle("单局反馈");
        playerFeedback.setDescription("请从沉浸感、线索清晰度、AI 角色稳定性和节奏感给出本局反馈。");
        playerFeedback.setDimensions(List.of(
                buildFeedbackDimension("immersion", "沉浸感", "角色代入、氛围和场景叙事是否成立"),
                buildFeedbackDimension("clue_clarity", "线索清晰度", "关键线索是否足够好理解、好验证"),
                buildFeedbackDimension("ai_consistency", "AI 角色稳定性", "NPC 回复是否保持身份和口径一致"),
                buildFeedbackDimension("pacing", "节奏感", "开局、调查、对质与收束是否拖沓")
        ));
        return playerFeedback;
    }

    private SessionSettlementVO.FeedbackDimension buildFeedbackDimension(String code, String label, String hint) {
        SessionSettlementVO.FeedbackDimension dimension = new SessionSettlementVO.FeedbackDimension();
        dimension.setCode(code);
        dimension.setLabel(label);
        dimension.setHint(hint);
        return dimension;
    }

    private void appendNpcReplyEvents(Long sessionId, NpcResponseVO aiResponse) {
        if (aiResponse.getNpcReplies() == null || aiResponse.getNpcReplies().isEmpty()) {
            if (!isBlank(aiResponse.getReplyText())) {
                appendTimeline(sessionId, "NPC_REPLY", "NPC", aiResponse.getReplyText(), null, null, "NPC", "NPC", "");
            }
            return;
        }
        for (NpcResponseVO.NpcReply npcReply : aiResponse.getNpcReplies()) {
            appendTimeline(
                    sessionId,
                    "NPC_REPLY",
                    "NPC",
                    npcReply.getReplyText(),
                    null,
                    npcReply.getNpcRoleId(),
                    firstNonBlank(npcReply.getRoleName(), "NPC"),
                    firstNonBlank(npcReply.getRoleName(), "NPC"),
                    ""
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
        SessionContextVO session = requireSession(sessionId);
        List<NpcResponseVO.MemoryWrite> storedMemory = new ArrayList<>(
                sessionMemoryMap.getOrDefault(sessionId, List.of())
        );
        for (NpcResponseVO.MemoryWrite memoryWrite : memoryWrites) {
            MemoryUpsertRequestDTO dto = new MemoryUpsertRequestDTO();
            dto.setSessionId(sessionId);
            dto.setMemoryType(memoryWrite.getMemoryType());
            dto.setSourceEventId("session-" + sessionId + "-v" + session.getSessionVersion());
            dto.setSummaryText(memoryWrite.getSummary());
            dto.setTags(List.of(
                    "script:" + session.getScriptId(),
                    "room:" + session.getRoomId(),
                    "stage:" + session.getCurrentStageId()
            ));
            dto.setImportance(0.8D);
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
        restoreSessionStateIfAbsent(sessionId);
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

    private MatchTicketRuntime findReusableActiveTicket(Long playerUserId, Long scriptId) {
        if (playerUserId == null || scriptId == null) {
            return null;
        }
        List<MatchTicketRuntime> activeSameScriptTickets = ticketRuntimeMap.values().stream()
                .filter(runtime -> Objects.equals(playerUserId, runtime.playerUserId))
                .filter(runtime -> !isTerminalStatus(runtime.matchStatus))
                .filter(runtime -> Objects.equals(scriptId, runtime.scriptId))
                .sorted(Comparator
                        .comparing((MatchTicketRuntime item) -> item.enqueueTime)
                        .thenComparingLong(item -> item.ticketId))
                .toList();
        if (activeSameScriptTickets.isEmpty()) {
            return null;
        }
        MatchTicketRuntime primaryTicket = activeSameScriptTickets.getFirst();
        for (int index = 1; index < activeSameScriptTickets.size(); index++) {
            cancelTicketRuntime(
                    activeSameScriptTickets.get(index),
                    "重复匹配请求已自动折叠",
                    "系统已保留更早的匹配队列，请继续使用原有匹配"
            );
        }
        return primaryTicket;
    }

    private MatchTicketRuntime findBlockingActiveTicket(Long playerUserId, Long excludedScriptId) {
        if (playerUserId == null) {
            return null;
        }
        return ticketRuntimeMap.values().stream()
                .filter(runtime -> Objects.equals(playerUserId, runtime.playerUserId))
                .filter(runtime -> !isTerminalStatus(runtime.matchStatus))
                .filter(runtime -> !Objects.equals(excludedScriptId, runtime.scriptId))
                .sorted(Comparator
                        .comparing((MatchTicketRuntime item) -> item.enqueueTime)
                        .thenComparingLong(item -> item.ticketId))
                .findFirst()
                .orElse(null);
    }

    private void cancelTicketRuntime(MatchTicketRuntime runtime, String summary, String fallbackSuggestion) {
        if (runtime == null || isTerminalStatus(runtime.matchStatus)) {
            return;
        }
        CandidateRoomGroup group = runtime.candidateGroupKey == null
                ? null
                : candidateRoomGroupMap.get(runtime.candidateGroupKey);
        boolean shouldRequeueGroup = group != null
                && group.requiresConfirmation
                && group.roomId == null
                && (group.currentCandidateId != null
                    || "CANDIDATE_READY".equals(runtime.matchStatus)
                    || runtime.confirmedEntry);
        if (group != null) {
            synchronized (group) {
                group.memberTicketIds.remove(runtime.ticketId);
                group.confirmedTicketIds.remove(runtime.ticketId);
                if (shouldRequeueGroup) {
                    resetRemainingMembersToPending(group);
                } else if (group.roomId == null) {
                    activeCandidateGroupIndex.put(group.poolKey, group.groupKey);
                }
            }
        }
        runtime.matchStatus = "CANCELLED";
        runtime.status = 4;
        runtime.confirmedEntry = false;
        runtime.currentCandidateId = null;
        runtime.roomId = null;
        runtime.candidateRoomId = null;
        runtime.candidateSessionId = null;
        runtime.cancelledAt = LocalDateTime.now();
        runtime.lastUpdatedAt = runtime.cancelledAt;
        runtime.suggestions = List.of(summary, "可以返回大厅重新选择剧本");
        runtime.fallbackSuggestion = fallbackSuggestion;
    }

    private DemoScript requireScript(Long scriptId) {
        DemoScript script = scripts.get(scriptId);
        if (script == null) {
            throw new BusinessException("剧本不存在或不可匹配");
        }
        return script;
    }

    private List<String> normalizeTags(List<String> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        return source.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    private int capEstimatedWaitSeconds(int defaultSeconds, Integer maxWaitSeconds) {
        int boundedDefault = Math.min(Math.max(defaultSeconds, 1), 180);
        if (maxWaitSeconds == null || maxWaitSeconds <= 0) {
            return boundedDefault;
        }
        return Math.min(boundedDefault, maxWaitSeconds);
    }

    private String buildMatchPoolKey(MatchTicketRuntime runtime) {
        return String.valueOf(runtime.scriptId);
    }

    private String buildCandidateGroupKey(long scriptId) {
        return scriptId + "-" + candidateGroupSequence.getAndIncrement();
    }

    private CandidateRoomGroup getOrCreateCandidateGroup(MatchTicketRuntime runtime) {
        String poolKey = firstNonBlank(runtime.matchPoolKey, String.valueOf(runtime.scriptId));
        String activeKey = activeCandidateGroupIndex.get(poolKey);
        if (!isBlank(activeKey)) {
            CandidateRoomGroup activeGroup = candidateRoomGroupMap.get(activeKey);
            if (activeGroup != null
                    && activeGroup.roomId == null
                    && !activeGroup.lockedForConfirmation
                    && hasAvailableSlot(activeGroup)) {
                return activeGroup;
            }
        }

        String key = buildCandidateGroupKey(runtime.scriptId);
        CandidateRoomGroup newGroup = new CandidateRoomGroup(
                key,
                poolKey,
                runtime.scriptId,
                Math.max(1, runtime.playerCountMin),
                false
        );
        candidateRoomGroupMap.put(key, newGroup);
        activeCandidateGroupIndex.put(poolKey, key);
        return newGroup;
    }

    private boolean hasAvailableSlot(CandidateRoomGroup group) {
        if (group == null) {
            return false;
        }
        return resolveGroupMembersForRound(group).size() < Math.max(1, group.requiredPlayerCount);
    }

    private void registerGroupMember(CandidateRoomGroup group, Long ticketId) {
        if (group == null || ticketId == null) {
            return;
        }
        group.memberTicketIds.add(ticketId);
    }

    private CandidateRoomGroup ensureCandidateGroupMembership(MatchTicketRuntime runtime) {
        CandidateRoomGroup group = runtime.candidateGroupKey == null
                ? null
                : candidateRoomGroupMap.get(runtime.candidateGroupKey);
        if (group == null) {
            group = getOrCreateCandidateGroup(runtime);
            runtime.candidateGroupKey = group.groupKey;
        }
        registerGroupMember(group, runtime.ticketId);
        return group;
    }

    private List<MatchTicketRuntime> resolveGroupMembersForRound(CandidateRoomGroup group) {
        if (group == null) {
            return List.of();
        }
        List<MatchTicketRuntime> members = new ArrayList<>();
        for (Long ticketId : group.memberTicketIds) {
            MatchTicketRuntime member = ticketRuntimeMap.get(ticketId);
            if (member == null || !Objects.equals(group.groupKey, member.candidateGroupKey)) {
                continue;
            }
            if ("FAILED".equals(member.matchStatus) || "CANCELLED".equals(member.matchStatus)) {
                continue;
            }
            members.add(member);
        }
        members.sort(Comparator
                .comparing((MatchTicketRuntime item) -> item.enqueueTime)
                .thenComparingLong(item -> item.ticketId));
        return members;
    }

    private int resolveRequiredPlayerCount(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        if (group != null) {
            return Math.max(1, group.requiredPlayerCount);
        }
        return Math.max(1, runtime.playerCountMin);
    }

    private int resolveCurrentPlayerCount(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        if (group == null) {
            return runtime.playerUserId == null ? Math.max(1, runtime.playerCountMin) : 1;
        }
        int currentCount = resolveGroupMembersForRound(group).size();
        if (!group.requiresConfirmation && !isRealPlayerQueue(group, runtime)) {
            return Math.max(currentCount, group.requiredPlayerCount);
        }
        return currentCount;
    }

    private boolean isRealPlayerQueue(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        if (runtime != null && runtime.playerUserId != null) {
            return true;
        }
        if (group == null) {
            return false;
        }
        for (MatchTicketRuntime member : resolveGroupMembersForRound(group)) {
            if (member.playerUserId != null) {
                return true;
            }
        }
        return false;
    }

    private int resolveConfirmedPlayerCount(CandidateRoomGroup group) {
        if (group == null) {
            return 0;
        }
        int confirmedCount = 0;
        for (MatchTicketRuntime member : resolveGroupMembersForRound(group)) {
            if (group.confirmedTicketIds.contains(member.ticketId) || member.confirmedEntry) {
                confirmedCount++;
            }
        }
        return confirmedCount;
    }

    private void markPendingMatch(MatchTicketRuntime runtime, int waitStage, int currentCount, int requiredPlayers) {
        runtime.matchStatus = "PENDING_MATCH";
        runtime.status = 0;
        runtime.waitStage = waitStage;
        runtime.currentCandidateId = null;
        runtime.candidateRoomId = null;
        runtime.candidateSessionId = null;
        runtime.roomId = null;
        runtime.confirmedEntry = false;
        runtime.suggestions = List.of(
                "正在等待更多玩家加入（" + currentCount + "/" + requiredPlayers + "）",
                "人数凑齐后会一起进入同一个全新剧本房间"
        );
    }

    private void prepareCandidateGroup(CandidateRoomGroup group) {
        if (group == null) {
            return;
        }
        group.lockedForConfirmation = true;
        if (isBlank(group.currentCandidateId)) {
            group.candidateRound += 1;
            group.currentCandidateId = "candidate-" + group.groupKey + "-round-" + group.candidateRound;
        }
    }

    private CandidateRoomGroup findReusableActiveGroup(String poolKey, String excludedGroupKey) {
        String activeKey = activeCandidateGroupIndex.get(poolKey);
        if (isBlank(activeKey) || Objects.equals(activeKey, excludedGroupKey)) {
            return null;
        }
        CandidateRoomGroup targetGroup = candidateRoomGroupMap.get(activeKey);
        if (targetGroup == null
                || targetGroup.roomId != null
                || targetGroup.lockedForConfirmation
                || !hasAvailableSlot(targetGroup)) {
            return null;
        }
        return targetGroup;
    }

    private CandidateRoomGroup mergeQueueIfNeeded(CandidateRoomGroup sourceGroup) {
        if (sourceGroup == null) {
            return null;
        }
        CandidateRoomGroup targetGroup = findReusableActiveGroup(sourceGroup.poolKey, sourceGroup.groupKey);
        if (targetGroup == null) {
            return sourceGroup;
        }
        for (MatchTicketRuntime member : resolveGroupMembersForRound(sourceGroup)) {
            targetGroup.memberTicketIds.add(member.ticketId);
            member.candidateGroupKey = targetGroup.groupKey;
            member.currentCandidateId = null;
        }
        sourceGroup.memberTicketIds.clear();
        sourceGroup.confirmedTicketIds.clear();
        sourceGroup.currentCandidateId = null;
        sourceGroup.lockedForConfirmation = false;
        return targetGroup;
    }

    private void syncCandidateReadyState(CandidateRoomGroup group, int currentCount, int confirmedCount) {
        if (group == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        int requiredPlayers = group.requiredPlayerCount;
        for (MatchTicketRuntime member : resolveGroupMembersForRound(group)) {
            member.matchStatus = "CANDIDATE_READY";
            member.status = 1;
            member.waitStage = 2;
            member.currentCandidateId = group.currentCandidateId;
            member.candidateRoomId = null;
            member.candidateSessionId = null;
            member.roomId = null;
            member.lastUpdatedAt = now;
            member.suggestions = Boolean.TRUE.equals(member.confirmedEntry)
                    ? List.of(
                            "你已确认进入，等待其他玩家确认（" + confirmedCount + "/" + requiredPlayers + "）",
                            "任一玩家拒绝后，其余玩家会回到共享等待队列"
                    )
                    : List.of(
                            "候选局已组成（" + currentCount + "/" + requiredPlayers + "），请确认是否进入",
                            "只有全员确认后才会创建新的房间和新的时间线"
                    );
        }
    }

    private MatchTicketVO promoteGroupToMatched(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        LocalDateTime now = LocalDateTime.now();
        if (group != null) {
            if (group.roomId == null) {
                Long roomId = ensureOpeningContext(runtime);
                group.roomId = roomId;
                group.openingContext = openingContextMap.get(roomId);
                if (group.openingContext != null) {
                    group.sessionContext = sessionContextMap.get(group.openingContext.getSessionId());
                }
            }
            activeCandidateGroupIndex.remove(group.poolKey, group.groupKey);
            for (MatchTicketRuntime member : resolveGroupMembersForRound(group)) {
                member.matchStatus = "MATCHED";
                member.status = 2;
                member.waitStage = 2;
                member.currentCandidateId = group.currentCandidateId;
                member.candidateRoomId = group.roomId;
                member.roomId = group.roomId;
                member.candidateSessionId = resolveGroupSessionId(group);
                member.confirmedEntry = true;
                member.lastUpdatedAt = now;
                member.suggestions = List.of(
                        "人数已凑齐，可直接进入同一个剧本房间",
                        "本轮将使用新的房间号和新的会话时间线"
                );
            }
            runtime.candidateRoomId = group.roomId;
            runtime.roomId = group.roomId;
            runtime.candidateSessionId = resolveGroupSessionId(group);
            return toMatchTicket(runtime);
        }

        runtime.matchStatus = "MATCHED";
        runtime.status = 2;
        runtime.waitStage = 2;
        runtime.confirmedEntry = true;
        runtime.currentCandidateId = "candidate-" + runtime.ticketId;
        runtime.candidateRoomId = ensureOpeningContext(runtime);
        runtime.roomId = runtime.candidateRoomId;
        runtime.candidateSessionId = resolveCandidateSessionId(null, runtime);
        runtime.lastUpdatedAt = now;
        runtime.suggestions = List.of(
                "人数已凑齐，可直接进入同一个剧本房间",
                "本轮将使用新的房间号和新的会话时间线"
        );
        return toMatchTicket(runtime);
    }

    private Long resolveGroupSessionId(CandidateRoomGroup group) {
        if (group == null) {
            return null;
        }
        if (group.sessionContext != null) {
            return group.sessionContext.getSessionId();
        }
        if (group.roomId == null) {
            return null;
        }
        RoomRuntime roomRuntime = roomRuntimeMap.get(group.roomId);
        return roomRuntime == null ? null : roomRuntime.sessionId;
    }

    private void resetRemainingMembersToPending(CandidateRoomGroup group) {
        if (group == null) {
            return;
        }
        CandidateRoomGroup pendingGroup = mergeQueueIfNeeded(group);
        if (pendingGroup == null) {
            return;
        }
        group = pendingGroup;
        group.lockedForConfirmation = false;
        group.currentCandidateId = null;
        group.confirmedTicketIds.clear();
        activeCandidateGroupIndex.put(group.poolKey, group.groupKey);
        LocalDateTime now = LocalDateTime.now();
        for (MatchTicketRuntime member : resolveGroupMembersForRound(group)) {
            member.matchStatus = "PENDING_MATCH";
            member.status = 0;
            member.waitStage = 1;
            member.currentCandidateId = null;
            member.candidateRoomId = null;
            member.candidateSessionId = null;
            member.roomId = null;
            member.confirmedEntry = false;
            member.lastUpdatedAt = now;
            member.suggestions = List.of(
                    "有玩家拒绝进入，已返回共享等待队列",
                    "系统会继续为当前剧本补齐新的同局玩家"
            );
        }
    }

    private void advanceTicket(MatchTicketRuntime runtime) {
        if (isTerminalStatus(runtime.matchStatus)) {
            return;
        }

        runtime.pollCount++;
        runtime.lastUpdatedAt = LocalDateTime.now();
        if ("SUCCESS".equals(runtime.scenario)) {
            CandidateRoomGroup group = ensureCandidateGroupMembership(runtime);
            int requiredPlayers = resolveRequiredPlayerCount(group, runtime);
            int currentCount = resolveCurrentPlayerCount(group, runtime);

            if (runtime.pollCount == 1) {
                markPendingMatch(runtime, 1, currentCount, requiredPlayers);
                runtime.suggestions = List.of(
                        "正在按剧本人数与经验层级生成候选局",
                        "当前阶段优先保证成局质量"
                );
                return;
            }

            boolean twoPlayerFastTrack = requiredPlayers <= 2 && currentCount >= requiredPlayers;
            int candidatePoll = twoPlayerFastTrack ? 2 : 5;
            int matchedPoll = twoPlayerFastTrack ? 2 : candidatePoll + 1;

            if (runtime.pollCount < candidatePoll || currentCount < requiredPlayers) {
                markPendingMatch(runtime, (int) runtime.pollCount, currentCount, requiredPlayers);
                return;
            }

            if (group != null && group.requiresConfirmation) {
                synchronized (group) {
                    currentCount = resolveCurrentPlayerCount(group, runtime);
                    if (currentCount < requiredPlayers) {
                        markPendingMatch(runtime, (int) runtime.pollCount, currentCount, requiredPlayers);
                        return;
                    }
                    prepareCandidateGroup(group);
                    int confirmedCount = resolveConfirmedPlayerCount(group);
                    syncCandidateReadyState(group, currentCount, confirmedCount);
                    if (confirmedCount < requiredPlayers) {
                        return;
                    }
                    promoteGroupToMatched(group, runtime);
                    return;
                }
            }

            if (!twoPlayerFastTrack && runtime.pollCount == candidatePoll) {
                runtime.matchStatus = "CANDIDATE_READY";
                runtime.status = 1;
                runtime.waitStage = 2;
                runtime.currentCandidateId = "candidate-" + runtime.ticketId;
                runtime.suggestions = List.of(
                        "候选局已组成，正在锁定开局前的最后准备",
                        "下一次轮询将创建新的房间与新的时间线"
                );
                return;
            }

            if (runtime.pollCount < matchedPoll) {
                markPendingMatch(runtime, (int) runtime.pollCount, currentCount, requiredPlayers);
                runtime.suggestions = List.of(
                        "当前候选局仍在等待最后确认",
                        "匹配条件已经接近满足"
                );
                return;
            }

            if (group != null) {
                synchronized (group) {
                    prepareCandidateGroup(group);
                    promoteGroupToMatched(group, runtime);
                }
            } else {
                promoteGroupToMatched(null, runtime);
            }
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

    @Override
    public MatchTicketVO confirmMatchTicket(Long ticketId) {
        MatchTicketRuntime runtime = requireTicket(ticketId);
        if (isTerminalStatus(runtime.matchStatus)) {
            return toMatchTicket(runtime);
        }

        CandidateRoomGroup group = runtime.candidateGroupKey == null
                ? null
                : candidateRoomGroupMap.get(runtime.candidateGroupKey);
        int requiredPlayers = resolveRequiredPlayerCount(group, runtime);
        int currentCount = resolveCurrentPlayerCount(group, runtime);
        if (group == null || !group.requiresConfirmation || currentCount < requiredPlayers) {
            throw new BusinessException("当前候选局尚未进入确认阶段");
        }

        synchronized (group) {
            prepareCandidateGroup(group);
            group.confirmedTicketIds.add(runtime.ticketId);
            runtime.confirmedEntry = true;
            runtime.lastUpdatedAt = LocalDateTime.now();

            int confirmedCount = resolveConfirmedPlayerCount(group);
            syncCandidateReadyState(group, currentCount, confirmedCount);
            if (confirmedCount >= requiredPlayers) {
                promoteGroupToMatched(group, runtime);
            }
        }
        return toMatchTicket(runtime);
    }

    private Long ensureOpeningContext(MatchTicketRuntime runtime) {
        CandidateRoomGroup group = runtime.candidateGroupKey == null
                ? null
                : candidateRoomGroupMap.get(runtime.candidateGroupKey);
        if (runtime.candidateGroupKey != null) {
            if (group != null && group.roomId != null && openingContextMap.containsKey(group.roomId)) {
                runtime.candidateSessionId = resolveGroupSessionId(group);
                return group.roomId;
            }
        }
        if (runtime.candidateRoomId != null && openingContextMap.containsKey(runtime.candidateRoomId)) {
            runtime.candidateSessionId = resolveCandidateSessionId(group, runtime);
            return runtime.candidateRoomId;
        }

        long roomId = roomIdSequence.incrementAndGet();
        long sessionId = sessionIdSequence.incrementAndGet();
        List<MatchTicketRuntime> groupMembers = resolveGroupMembers(group, runtime);
        RoomRuntime roomRuntime = buildRoomRuntime(roomId, sessionId, runtime, groupMembers);
        roomRuntimeMap.put(roomId, roomRuntime);
        sessionRoomIndexMap.put(sessionId, roomId);

        OpeningContextVO openingContext = buildOpeningContextForViewer(roomRuntime, roomRuntime.defaultViewerUserId());
        openingContextMap.put(roomId, openingContext);

        SessionContextVO sessionContext = buildSessionContextSeed(roomRuntime);
        sessionContextMap.put(sessionId, sessionContext);

        if (group != null) {
            group.roomId = roomId;
            group.openingContext = openingContext;
            group.sessionContext = sessionContext;
            activeCandidateGroupIndex.remove(group.poolKey, group.groupKey);
        }

        appendTimeline(
                sessionId,
                "SYSTEM",
                "SYSTEM",
                "房间已进入开局后的首轮调查。"
        );
        sessionContext.setRecentEvents(buildRecentEvents(sessionId));

        settlementMap.put(sessionId, buildSessionSettlement(roomRuntime));
        persistSessionState(roomRuntime, sessionContext);

        return roomId;
    }

    private OpeningContextVO.AssignedRole buildAssignedRole(RoleProfile roleProfile) {
        OpeningContextVO.AssignedRole assignedRole = new OpeningContextVO.AssignedRole();
        assignedRole.setRoleId(roleProfile.roleId);
        assignedRole.setRoleName(roleProfile.roleName);
        assignedRole.setRoleType(roleProfile.roleType);
        assignedRole.setCamp(roleProfile.camp);
        assignedRole.setPublicSetting(roleProfile.publicSetting);
        assignedRole.setPrivateSetting(roleProfile.privateSetting);
        assignedRole.setSpeakingStyle(roleProfile.speakingStyle);
        assignedRole.setGoals(roleProfile.goals);
        assignedRole.setTaboos(roleProfile.taboos);
        return assignedRole;
    }

    private SessionContextVO.SelfRole buildSelfRole(RoleProfile roleProfile) {
        SessionContextVO.SelfRole selfRole = new SessionContextVO.SelfRole();
        selfRole.setRoleId(roleProfile.roleId);
        selfRole.setRoleName(roleProfile.roleName);
        selfRole.setRoleType(roleProfile.roleType);
        selfRole.setCamp(roleProfile.camp);
        selfRole.setPublicSetting(roleProfile.publicSetting);
        selfRole.setPrivateSetting(roleProfile.privateSetting);
        selfRole.setSpeakingStyle(roleProfile.speakingStyle);
        selfRole.setGoals(roleProfile.goals);
        selfRole.setTaboos(roleProfile.taboos);
        return selfRole;
    }

    private RoomRuntime requireRoomRuntimeBySession(Long sessionId) {
        restoreSessionStateIfAbsent(sessionId);
        Long roomId = sessionRoomIndexMap.get(sessionId);
        RoomRuntime roomRuntime = roomId == null ? null : roomRuntimeMap.get(roomId);
        if (roomRuntime == null) {
            throw new BusinessException("房间上下文不存在");
        }
        return roomRuntime;
    }

    private void restoreRoomStateIfAbsent(Long roomId) {
        if (roomId == null || roomRuntimeMap.containsKey(roomId) || openingContextMap.containsKey(roomId)) {
            return;
        }
        findStoredSessionSnapshotByRoomId(roomId).ifPresent(this::restoreSessionSnapshot);
    }

    private void restoreSessionStateIfAbsent(Long sessionId) {
        if (sessionId == null || sessionContextMap.containsKey(sessionId)) {
            return;
        }
        findStoredSessionSnapshot(sessionId).ifPresent(this::restoreSessionSnapshot);
    }

    private Optional<LarpSessionRuntimeSnapshot> findStoredSessionSnapshotByRoomId(Long roomId) {
        try {
            return runtimeStateStore.findSessionSnapshotByRoomId(roomId);
        } catch (Exception exception) {
            log.warn("读取剧本房间运行态失败, roomId={}", roomId, exception);
            return Optional.empty();
        }
    }

    private Optional<LarpSessionRuntimeSnapshot> findStoredSessionSnapshot(Long sessionId) {
        try {
            return runtimeStateStore.findSessionSnapshot(sessionId);
        } catch (Exception exception) {
            log.warn("读取剧本会话运行态失败, sessionId={}", sessionId, exception);
            return Optional.empty();
        }
    }

    private void saveStoredSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
        if (snapshot == null || snapshot.getSessionId() == null) {
            return;
        }
        try {
            runtimeStateStore.saveSessionSnapshot(snapshot);
        } catch (Exception exception) {
            log.warn("保存剧本会话运行态失败, sessionId={}", snapshot.getSessionId(), exception);
        }
    }

    private Optional<PlayerActiveSessionVO> findStoredActiveSession(Long userId) {
        try {
            return runtimeStateStore.findActiveSession(userId);
        } catch (Exception exception) {
            log.warn("读取玩家活跃会话失败, userId={}", userId, exception);
            return Optional.empty();
        }
    }

    private void saveStoredActiveSession(Long userId, PlayerActiveSessionVO activeSession) {
        if (userId == null || activeSession == null) {
            return;
        }
        try {
            runtimeStateStore.saveActiveSession(userId, activeSession);
        } catch (Exception exception) {
            log.warn("保存玩家活跃会话失败, userId={}, sessionId={}", userId, activeSession.getSessionId(), exception);
        }
    }

    private void clearStoredActiveSession(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            runtimeStateStore.clearActiveSession(userId);
        } catch (Exception exception) {
            log.warn("清理玩家活跃会话失败, userId={}", userId, exception);
        }
    }

    private void restoreSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
        if (snapshot == null || snapshot.getRoomId() == null || snapshot.getSessionId() == null) {
            return;
        }

        RoomRuntime restoredRoomRuntime = buildRoomRuntimeFromSnapshot(snapshot);
        roomRuntimeMap.put(snapshot.getRoomId(), restoredRoomRuntime);
        sessionRoomIndexMap.put(snapshot.getSessionId(), snapshot.getRoomId());

        if (snapshot.getOpeningContext() != null) {
            openingContextMap.put(snapshot.getRoomId(), snapshot.getOpeningContext());
        }
        if (snapshot.getSessionContext() != null) {
            sessionContextMap.put(snapshot.getSessionId(), snapshot.getSessionContext());
        }
        sessionTimelineMap.put(
                snapshot.getSessionId(),
                snapshot.getTimeline() == null ? new ArrayList<>() : new ArrayList<>(snapshot.getTimeline())
        );
        if (snapshot.getSettlement() != null) {
            settlementMap.put(snapshot.getSessionId(), snapshot.getSettlement());
        }
        if (snapshot.getMemoryWrites() != null) {
            sessionMemoryMap.put(snapshot.getSessionId(), new ArrayList<>(snapshot.getMemoryWrites()));
        }

        roomIdSequence.updateAndGet(value -> Math.max(value, snapshot.getRoomId()));
        sessionIdSequence.updateAndGet(value -> Math.max(value, snapshot.getSessionId()));
        long maxTimelineEventId = sessionTimelineMap.getOrDefault(snapshot.getSessionId(), List.of()).stream()
                .map(SessionTimelineItemVO::getId)
                .filter(Objects::nonNull)
                .max(Long::compareTo)
                .orElse(5000L);
        eventIdSequence.updateAndGet(value -> Math.max(value, maxTimelineEventId));
        Long sessionVersion = snapshot.getSessionContext() == null ? null : snapshot.getSessionContext().getSessionVersion();
        long inferredActionId = sessionVersion == null ? 6000L : 6000L + sessionVersion;
        actionIdSequence.updateAndGet(value -> Math.max(value, inferredActionId));
    }

    private void persistSessionState(RoomRuntime roomRuntime, SessionContextVO sessionContext) {
        if (roomRuntime == null || sessionContext == null) {
            return;
        }
        saveStoredSessionSnapshot(buildSessionSnapshot(roomRuntime, sessionContext));
        persistActiveSessionRefs(roomRuntime, sessionContext);
    }

    private void persistActiveSessionRefs(RoomRuntime roomRuntime, SessionContextVO sessionContext) {
        if (roomRuntime == null || sessionContext == null || roomRuntime.playerAssignments == null) {
            return;
        }
        for (PlayerSeatAssignment assignment : roomRuntime.playerAssignments) {
            if (assignment == null || assignment.userId == null) {
                continue;
            }
            if (isEndedSession(sessionContext)) {
                clearedActiveSessionUsers.add(assignment.userId);
                clearStoredActiveSession(assignment.userId);
                continue;
            }
            clearedActiveSessionUsers.remove(assignment.userId);
            PlayerActiveSessionVO activeSessionVO = new PlayerActiveSessionVO();
            activeSessionVO.setSessionId(sessionContext.getSessionId());
            activeSessionVO.setRoomId(sessionContext.getRoomId());
            activeSessionVO.setScriptId(sessionContext.getScriptId());
            activeSessionVO.setSessionStatus(sessionContext.getSessionStatus());
            activeSessionVO.setCurrentStageId(sessionContext.getCurrentStageId());
            activeSessionVO.setCurrentStageName(sessionContext.getCurrentStageName());
            activeSessionVO.setLastActiveAt(LocalDateTime.now());
            saveStoredActiveSession(assignment.userId, activeSessionVO);
        }
    }

    private PlayerActiveSessionVO buildActiveSessionFromRuntime(Long userId) {
        if (userId == null) {
            return null;
        }
        return roomRuntimeMap.values().stream()
                .filter(roomRuntime -> roomRuntime.playerAssignments != null
                        && roomRuntime.playerAssignments.stream().anyMatch(assignment ->
                        assignment != null && Objects.equals(userId, assignment.userId)))
                .filter(roomRuntime -> !isEndedSession(sessionContextMap.get(roomRuntime.sessionId)))
                .max(Comparator.comparingLong(roomRuntime -> roomRuntime.sessionId))
                .map(roomRuntime -> {
                    SessionContextVO sessionContext = sessionContextMap.get(roomRuntime.sessionId);
                    if (sessionContext == null) {
                        return null;
                    }
                    PlayerActiveSessionVO activeSessionVO = new PlayerActiveSessionVO();
                    activeSessionVO.setSessionId(sessionContext.getSessionId());
                    activeSessionVO.setRoomId(sessionContext.getRoomId());
                    activeSessionVO.setScriptId(sessionContext.getScriptId());
                    activeSessionVO.setSessionStatus(sessionContext.getSessionStatus());
                    activeSessionVO.setCurrentStageId(sessionContext.getCurrentStageId());
                    activeSessionVO.setCurrentStageName(sessionContext.getCurrentStageName());
                    activeSessionVO.setLastActiveAt(LocalDateTime.now());
                    return activeSessionVO;
                })
                .orElse(null);
    }

    private boolean isEndedSession(SessionContextVO sessionContext) {
        if (sessionContext == null) {
            return false;
        }
        String sessionStatus = firstNonBlank(sessionContext.getSessionStatus()).toUpperCase(Locale.ROOT);
        return ENDED_SESSION_STATUSES.contains(sessionStatus)
                || Objects.equals(STAGE_ENDING, sessionContext.getCurrentStageId());
    }

    private LarpSessionRuntimeSnapshot buildSessionSnapshot(RoomRuntime roomRuntime, SessionContextVO sessionContext) {
        LarpSessionRuntimeSnapshot snapshot = new LarpSessionRuntimeSnapshot();
        snapshot.setRoomId(roomRuntime.roomId);
        snapshot.setSessionId(roomRuntime.sessionId);
        snapshot.setScriptId(roomRuntime.scriptId);
        snapshot.setScriptVersionId(roomRuntime.scriptVersionId);
        snapshot.setRoomStatus(roomRuntime.roomStatus);
        snapshot.setSessionStatus(roomRuntime.sessionStatus);
        snapshot.setOpeningNarrative(roomRuntime.openingNarrative);
        snapshot.setCurrentStageId(roomRuntime.currentStageId);
        snapshot.setCurrentStageName(roomRuntime.currentStageName);
        snapshot.setOpeningContext(buildOpeningContextForViewer(roomRuntime, roomRuntime.defaultViewerUserId()));
        snapshot.setSessionContext(sessionContext);
        snapshot.setSettlement(settlementMap.get(sessionContext.getSessionId()));
        snapshot.setTimeline(new ArrayList<>(sessionTimelineMap.getOrDefault(sessionContext.getSessionId(), List.of())));
        snapshot.setMemoryWrites(new ArrayList<>(sessionMemoryMap.getOrDefault(sessionContext.getSessionId(), List.of())));
        snapshot.setPlayerRoles(roomRuntime.playerRoles.stream().map(this::toRoleProfileSnapshot).toList());
        snapshot.setNpcRoles(roomRuntime.npcRoles.stream().map(this::toRoleProfileSnapshot).toList());
        snapshot.setPlayerAssignments(roomRuntime.playerAssignments.stream().map(this::toPlayerAssignmentSnapshot).toList());
        snapshot.setOpeningClues(new ArrayList<>(roomRuntime.openingClues));
        snapshot.setSessionClues(sessionContext.getVisibleClues() == null ? List.of() : new ArrayList<>(sessionContext.getVisibleClues()));
        snapshot.setPlotStages(roomRuntime.plotRuntime.stagesByRuntimeId.values().stream().map(this::toPlotStageSnapshot).toList());
        snapshot.setPlotClues(roomRuntime.plotRuntime.cluesByRuntimeStageId.values().stream()
                .flatMap(List::stream)
                .map(this::toPlotClueSnapshot)
                .toList());
        snapshot.setPlotBranches(roomRuntime.plotRuntime.branchesByRuntimeStageId.values().stream()
                .flatMap(List::stream)
                .map(this::toPlotBranchSnapshot)
                .toList());
        return snapshot;
    }

    private RoomRuntime buildRoomRuntimeFromSnapshot(LarpSessionRuntimeSnapshot snapshot) {
        List<RoleProfile> playerRoles = snapshot.getPlayerRoles() == null
                ? List.of()
                : snapshot.getPlayerRoles().stream().map(this::toRoleProfile).toList();
        List<RoleProfile> npcRoles = snapshot.getNpcRoles() == null
                ? List.of()
                : snapshot.getNpcRoles().stream().map(this::toRoleProfile).toList();
        Map<Long, RoleProfile> roleProfileMap = new HashMap<>();
        for (RoleProfile playerRole : playerRoles) {
            roleProfileMap.put(playerRole.roleId(), playerRole);
        }
        for (RoleProfile npcRole : npcRoles) {
            roleProfileMap.put(npcRole.roleId(), npcRole);
        }
        List<PlayerSeatAssignment> playerAssignments = snapshot.getPlayerAssignments() == null
                ? List.of()
                : snapshot.getPlayerAssignments().stream()
                        .map(item -> new PlayerSeatAssignment(
                                item.getUserId(),
                                item.getTicketId(),
                                roleProfileMap.get(item.getRoleId()),
                                item.getDisplayName(),
                                item.getAvatar()
                        ))
                        .filter(item -> item.roleProfile != null)
                        .toList();

        return new RoomRuntime(
                snapshot.getRoomId(),
                snapshot.getSessionId(),
                snapshot.getScriptId(),
                snapshot.getScriptVersionId(),
                firstNonBlank(snapshot.getRoomStatus(), "PREPARING"),
                firstNonBlank(snapshot.getSessionStatus(), "PLAYING"),
                firstNonBlank(snapshot.getOpeningNarrative()),
                firstNonBlank(snapshot.getCurrentStageId(), STAGE_OPENING),
                firstNonBlank(snapshot.getCurrentStageName(), "当前阶段"),
                playerRoles,
                npcRoles,
                playerAssignments,
                snapshot.getOpeningClues() == null ? List.of() : new ArrayList<>(snapshot.getOpeningClues()),
                snapshot.getSessionClues() == null ? List.of() : new ArrayList<>(snapshot.getSessionClues()),
                buildPlotRuntimeFromSnapshot(snapshot)
        );
    }

    private PlotRuntime buildPlotRuntimeFromSnapshot(LarpSessionRuntimeSnapshot snapshot) {
        if (snapshot == null) {
            return PlotRuntime.empty();
        }
        Map<String, PlotStageRuntime> stagesByRuntimeId = new LinkedHashMap<>();
        Map<String, PlotStageRuntime> stagesByNodeCode = new LinkedHashMap<>();
        for (LarpSessionRuntimeSnapshot.PlotStageSnapshot stageSnapshot : snapshot.getPlotStages() == null ? List.<LarpSessionRuntimeSnapshot.PlotStageSnapshot>of() : snapshot.getPlotStages()) {
            PlotStageRuntime stage = new PlotStageRuntime(
                    stageSnapshot.getRuntimeStageId(),
                    firstNonBlank(stageSnapshot.getNodeCode()),
                    firstNonBlank(stageSnapshot.getNodeType()),
                    firstNonBlank(stageSnapshot.getStageName(), "当前阶段"),
                    firstNonBlank(stageSnapshot.getSummary())
            );
            stagesByRuntimeId.put(stage.runtimeStageId(), stage);
            if (!stage.nodeCode().isBlank()) {
                stagesByNodeCode.put(stage.nodeCode(), stage);
            }
        }

        Map<String, List<PlotClueRuntime>> cluesByRuntimeStageId = new LinkedHashMap<>();
        for (LarpSessionRuntimeSnapshot.PlotClueSnapshot clueSnapshot : snapshot.getPlotClues() == null ? List.<LarpSessionRuntimeSnapshot.PlotClueSnapshot>of() : snapshot.getPlotClues()) {
            cluesByRuntimeStageId.computeIfAbsent(clueSnapshot.getRuntimeStageId(), key -> new ArrayList<>())
                    .add(new PlotClueRuntime(
                            clueSnapshot.getRuntimeStageId(),
                            clueSnapshot.getClueId(),
                            clueSnapshot.getTitle()
                    ));
        }

        Map<String, List<PlotBranchRuntime>> branchesByRuntimeStageId = new LinkedHashMap<>();
        for (LarpSessionRuntimeSnapshot.PlotBranchSnapshot branchSnapshot : snapshot.getPlotBranches() == null ? List.<LarpSessionRuntimeSnapshot.PlotBranchSnapshot>of() : snapshot.getPlotBranches()) {
            branchesByRuntimeStageId.computeIfAbsent(branchSnapshot.getRuntimeStageId(), key -> new ArrayList<>())
                    .add(new PlotBranchRuntime(
                            branchSnapshot.getRuntimeStageId(),
                            branchSnapshot.getFromNodeCode(),
                            branchSnapshot.getToNodeCode(),
                            branchSnapshot.getBranchTitle(),
                            branchSnapshot.getTriggerRule()
                    ));
        }

        return new PlotRuntime(
                Map.copyOf(stagesByRuntimeId),
                Map.copyOf(stagesByNodeCode),
                PlotRuntime.immutableClueListMap(cluesByRuntimeStageId),
                PlotRuntime.immutableBranchListMap(branchesByRuntimeStageId)
        );
    }

    private LarpSessionRuntimeSnapshot.RoleProfileSnapshot toRoleProfileSnapshot(RoleProfile roleProfile) {
        LarpSessionRuntimeSnapshot.RoleProfileSnapshot snapshot = new LarpSessionRuntimeSnapshot.RoleProfileSnapshot();
        snapshot.setRoleId(roleProfile.roleId());
        snapshot.setRoleName(roleProfile.roleName());
        snapshot.setRoleType(roleProfile.roleType());
        snapshot.setCamp(roleProfile.camp());
        snapshot.setPublicSetting(roleProfile.publicSetting());
        snapshot.setPrivateSetting(roleProfile.privateSetting());
        snapshot.setSpeakingStyle(roleProfile.speakingStyle());
        snapshot.setGoals(roleProfile.goals());
        snapshot.setTaboos(roleProfile.taboos());
        return snapshot;
    }

    private RoleProfile toRoleProfile(LarpSessionRuntimeSnapshot.RoleProfileSnapshot snapshot) {
        return new RoleProfile(
                snapshot.getRoleId(),
                snapshot.getRoleName(),
                snapshot.getRoleType(),
                snapshot.getCamp(),
                snapshot.getPublicSetting(),
                snapshot.getPrivateSetting(),
                snapshot.getSpeakingStyle(),
                snapshot.getGoals() == null ? List.of() : List.copyOf(snapshot.getGoals()),
                snapshot.getTaboos() == null ? List.of() : List.copyOf(snapshot.getTaboos())
        );
    }

    private LarpSessionRuntimeSnapshot.PlayerAssignmentSnapshot toPlayerAssignmentSnapshot(PlayerSeatAssignment assignment) {
        LarpSessionRuntimeSnapshot.PlayerAssignmentSnapshot snapshot = new LarpSessionRuntimeSnapshot.PlayerAssignmentSnapshot();
        snapshot.setUserId(assignment.userId);
        snapshot.setTicketId(assignment.ticketId);
        snapshot.setRoleId(assignment.roleProfile == null ? null : assignment.roleProfile.roleId());
        snapshot.setDisplayName(assignment.displayName);
        snapshot.setAvatar(assignment.avatar);
        return snapshot;
    }

    private LarpSessionRuntimeSnapshot.PlotStageSnapshot toPlotStageSnapshot(PlotStageRuntime stage) {
        LarpSessionRuntimeSnapshot.PlotStageSnapshot snapshot = new LarpSessionRuntimeSnapshot.PlotStageSnapshot();
        snapshot.setRuntimeStageId(stage.runtimeStageId());
        snapshot.setNodeCode(stage.nodeCode());
        snapshot.setNodeType(stage.nodeType());
        snapshot.setStageName(stage.stageName());
        snapshot.setSummary(stage.summary());
        return snapshot;
    }

    private LarpSessionRuntimeSnapshot.PlotClueSnapshot toPlotClueSnapshot(PlotClueRuntime clue) {
        LarpSessionRuntimeSnapshot.PlotClueSnapshot snapshot = new LarpSessionRuntimeSnapshot.PlotClueSnapshot();
        snapshot.setRuntimeStageId(clue.runtimeStageId());
        snapshot.setClueId(clue.clueId());
        snapshot.setTitle(clue.title());
        return snapshot;
    }

    private LarpSessionRuntimeSnapshot.PlotBranchSnapshot toPlotBranchSnapshot(PlotBranchRuntime branch) {
        LarpSessionRuntimeSnapshot.PlotBranchSnapshot snapshot = new LarpSessionRuntimeSnapshot.PlotBranchSnapshot();
        snapshot.setRuntimeStageId(branch.runtimeStageId());
        snapshot.setFromNodeCode(branch.fromNodeCode());
        snapshot.setToNodeCode(branch.toNodeCode());
        snapshot.setBranchTitle(branch.branchTitle());
        snapshot.setTriggerRule(branch.triggerRule());
        return snapshot;
    }

    private OpeningContextVO buildOpeningContextForViewer(RoomRuntime roomRuntime, Long viewerUserId) {
        PlayerSeatAssignment assignment = resolveViewerAssignment(roomRuntime, viewerUserId);
        RoleProfile assignedRole = assignment == null
                ? roomRuntime.playerRoles.get(0)
                : assignment.roleProfile;

        OpeningContextVO vo = new OpeningContextVO();
        vo.setRoomId(roomRuntime.roomId);
        vo.setSessionId(roomRuntime.sessionId);
        vo.setScriptId(roomRuntime.scriptId);
        vo.setRoomStatus(roomRuntime.roomStatus);
        vo.setRoleNames(roomRuntime.playerRoles.stream().map(role -> role.roleName).toList());
        vo.setAssignedRole(buildAssignedRole(assignedRole));
        vo.setOpeningNarrative(roomRuntime.openingNarrative);
        vo.setCurrentStageId(roomRuntime.currentStageId);
        vo.setCurrentStageName(roomRuntime.currentStageName);
        vo.setVisibleClues(new ArrayList<>(roomRuntime.openingClues));
        vo.setNpcSummaries(roomRuntime.npcRoles.stream()
                .map(role -> buildNpcSummary(
                        role.roleId,
                        role.roleName,
                        firstNonBlank(role.publicSetting, role.speakingStyle, "进入剧情后逐步显露身份")
                ))
                .toList());
        vo.setStageGuidance(buildOpeningStageGuidance(roomRuntime, vo.getVisibleClues(), vo.getNpcSummaries()));
        return vo;
    }

    private SessionContextVO buildSessionContextSeed(RoomRuntime roomRuntime) {
        RoleProfile seedRole = roomRuntime.playerAssignments.isEmpty()
                ? roomRuntime.playerRoles.get(0)
                : roomRuntime.playerAssignments.get(0).roleProfile;
        SessionContextVO context = new SessionContextVO();
        context.setSessionId(roomRuntime.sessionId);
        context.setRoomId(roomRuntime.roomId);
        context.setScriptId(roomRuntime.scriptId);
        context.setSessionVersion(1L);
        context.setSessionStatus(roomRuntime.sessionStatus);
        context.setCurrentStageId(roomRuntime.currentStageId);
        context.setCurrentStageName(roomRuntime.currentStageName);
        context.setSelfRole(buildSelfRole(seedRole));
        context.setVisibleClues(new ArrayList<>(roomRuntime.sessionClues));
        context.setAllowedActions(List.of("SPEAK", "INSPECT", "USE_CLUE"));
        context.setRecentEvents(List.of());
        context.setStageGuidance(buildSessionStageGuidance(roomRuntime, context));
        return context;
    }

    private SessionContextVO buildSessionContextForViewer(
            RoomRuntime roomRuntime,
            SessionContextVO baseSession,
            Long viewerUserId
    ) {
        PlayerSeatAssignment assignment = resolveViewerAssignment(roomRuntime, viewerUserId);
        RoleProfile selfRole = assignment == null
                ? roomRuntime.playerRoles.get(0)
                : assignment.roleProfile;

        SessionContextVO context = new SessionContextVO();
        context.setSessionId(baseSession.getSessionId());
        context.setRoomId(baseSession.getRoomId());
        context.setScriptId(baseSession.getScriptId());
        context.setSessionVersion(baseSession.getSessionVersion());
        context.setSessionStatus(baseSession.getSessionStatus());
        context.setCurrentStageId(baseSession.getCurrentStageId());
        context.setCurrentStageName(baseSession.getCurrentStageName());
        context.setSelfRole(buildSelfRole(selfRole));
        context.setVisibleClues(baseSession.getVisibleClues() == null
                ? List.of()
                : new ArrayList<>(baseSession.getVisibleClues()));
        context.setAllowedActions(baseSession.getAllowedActions() == null
                ? List.of()
                : new ArrayList<>(baseSession.getAllowedActions()));
        context.setRecentEvents(baseSession.getRecentEvents() == null
                ? List.of()
                : new ArrayList<>(baseSession.getRecentEvents()));
        context.setStageGuidance(buildSessionStageGuidance(roomRuntime, context));
        return context;
    }

    private OpeningContextVO.StageGuidance buildOpeningStageGuidance(
            RoomRuntime roomRuntime,
            List<OpeningContextVO.VisibleClue> visibleClues,
            List<OpeningContextVO.NpcSummary> npcSummaries
    ) {
        StageGuidanceSnapshot snapshot = buildStageGuidanceSnapshot(
                roomRuntime,
                visibleClues == null ? List.of() : visibleClues.stream().map(OpeningContextVO.VisibleClue::getTitle).toList(),
                npcSummaries == null ? List.of() : npcSummaries.stream().map(OpeningContextVO.NpcSummary::getRoleName).toList(),
                List.of()
        );
        OpeningContextVO.StageGuidance guidance = new OpeningContextVO.StageGuidance();
        guidance.setObjective(snapshot.objective());
        guidance.setNextStepHint(snapshot.nextStepHint());
        guidance.setSuggestedActions(snapshot.suggestedActions());
        guidance.setSuggestedTargets(snapshot.suggestedTargets());
        guidance.setSuggestedClues(snapshot.suggestedClues());
        return guidance;
    }

    private SessionContextVO.StageGuidance buildSessionStageGuidance(RoomRuntime roomRuntime, SessionContextVO context) {
        StageGuidanceSnapshot snapshot = buildStageGuidanceSnapshot(
                roomRuntime,
                context.getVisibleClues() == null ? List.of() : context.getVisibleClues().stream().map(SessionContextVO.VisibleClue::getTitle).toList(),
                roomRuntime.npcRoles.stream().map(role -> role.roleName).toList(),
                context.getRecentEvents() == null ? List.of() : context.getRecentEvents().stream().map(SessionContextVO.RecentEvent::getSummary).toList()
        );
        SessionContextVO.StageGuidance guidance = new SessionContextVO.StageGuidance();
        guidance.setObjective(snapshot.objective());
        guidance.setNextStepHint(snapshot.nextStepHint());
        guidance.setSuggestedActions(snapshot.suggestedActions());
        guidance.setSuggestedTargets(snapshot.suggestedTargets());
        guidance.setSuggestedClues(snapshot.suggestedClues());
        return guidance;
    }

    private StageGuidanceSnapshot buildStageGuidanceSnapshot(
            RoomRuntime roomRuntime,
            List<String> visibleClueTitles,
            List<String> suggestedTargets,
            List<String> recentSummaries
    ) {
        String stageId = firstNonBlank(roomRuntime == null ? null : roomRuntime.currentStageId, STAGE_OPENING);
        String stageName = firstNonBlank(
                roomRuntime == null ? null : roomRuntime.currentStageName,
                roomRuntime == null ? null : roomRuntime.resolveStageName(stageId, "当前阶段"),
                "当前阶段"
        );
        String stageSummary = roomRuntime == null ? "" : firstNonBlank(
                roomRuntime.plotRuntime.stageSummary(stageId),
                roomRuntime.openingNarrative
        );
        List<String> clueTitles = limitNonBlank(visibleClueTitles, 3);
        List<String> targetNames = limitNonBlank(
                suggestedTargets == null || suggestedTargets.isEmpty()
                        ? roomRuntime == null
                            ? List.of()
                            : roomRuntime.playerRoles.stream().map(role -> role.roleName).toList()
                        : suggestedTargets,
                3
        );

        if (Objects.equals(stageId, STAGE_INVESTIGATION)) {
            return new StageGuidanceSnapshot(
                    firstNonBlank(stageSummary, "交叉核对口供与线索矛盾，确认谁在篡改夜巡链路。"),
                    !clueTitles.isEmpty()
                            ? "先围绕 " + String.join("、", clueTitles) + " 逐条追问，优先确认彼此冲突的位置。"
                            : "优先对关键 NPC 发起调查，把互相冲突的口供先摊开对比。",
                    List.of("INSPECT", "USE_CLUE"),
                    targetNames,
                    clueTitles
            );
        }
        if (Objects.equals(stageId, STAGE_CONFRONTATION)) {
            return new StageGuidanceSnapshot(
                    firstNonBlank(stageSummary, "公开关键证据并完成终局指认，推动结算成立。"),
                    !clueTitles.isEmpty()
                            ? "先公开 " + clueTitles.getFirst() + "，再要求相关角色当场回应并完成站队。"
                            : "先公开最硬的证据，再逼问相关角色表态，避免无效空谈。",
                    List.of("USE_CLUE", "SPEAK"),
                    targetNames,
                    clueTitles
            );
        }

        String openingHint = !targetNames.isEmpty()
                ? "先从 " + targetNames.getFirst() + " 切入，再结合口供和已知线索确认夜巡是否失真。"
                : "先公开交流，再对关键角色发起调查，尽快找出第一处异常。";
        if (!recentSummaries.isEmpty()) {
            openingHint = recentSummaries.getLast();
        }
        return new StageGuidanceSnapshot(
                firstNonBlank(stageSummary, "先确认昨夜值夜链路是否存在异常，并找出第一处可验证的矛盾。"),
                openingHint,
                List.of("SPEAK", "INSPECT"),
                targetNames,
                clueTitles
        );
    }

    private List<String> limitNonBlank(List<String> items, int limit) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String item : items) {
            if (isBlank(item)) {
                continue;
            }
            if (!values.contains(item)) {
                values.add(item);
            }
            if (values.size() >= limit) {
                break;
            }
        }
        return values;
    }

    private PlayerSeatAssignment resolveViewerAssignment(RoomRuntime roomRuntime, Long viewerUserId) {
        if (roomRuntime == null || roomRuntime.playerAssignments.isEmpty()) {
            return null;
        }
        if (viewerUserId != null) {
            for (PlayerSeatAssignment assignment : roomRuntime.playerAssignments) {
                if (Objects.equals(viewerUserId, assignment.userId)) {
                    return assignment;
                }
            }
            throw new BusinessException("当前玩家不在该房间中");
        }
        return roomRuntime.playerAssignments.get(0);
    }

    private PlayerSeatAssignment resolvePlayerAssignment(RoomRuntime roomRuntime, Long viewerUserId, Long actorId) {
        PlayerSeatAssignment assignment = resolveViewerAssignment(roomRuntime, viewerUserId);
        if (assignment != null) {
            return assignment;
        }
        if (roomRuntime == null) {
            return null;
        }
        if (actorId != null) {
            for (PlayerSeatAssignment playerAssignment : roomRuntime.playerAssignments) {
                if (Objects.equals(actorId, playerAssignment.roleProfile.roleId)) {
                    return playerAssignment;
                }
            }
        }
        return roomRuntime.playerAssignments.isEmpty() ? null : roomRuntime.playerAssignments.get(0);
    }

    private RoleProfile resolvePlayerRole(RoomRuntime roomRuntime, Long viewerUserId, Long actorId) {
        PlayerSeatAssignment assignment = resolvePlayerAssignment(roomRuntime, viewerUserId, actorId);
        if (assignment != null) {
            return assignment.roleProfile;
        }
        return roomRuntime.playerRoles.isEmpty() ? buildFallbackRoleProfiles(1).get(0) : roomRuntime.playerRoles.get(0);
    }

    private boolean shouldTriggerNpcReply(RoomRuntime roomRuntime, SessionActionCreateDTO dto) {
        if (dto == null || isBlank(dto.getContent())) {
            return false;
        }
        if (resolveExplicitTargetNpc(roomRuntime, dto) != null || resolveRelevantTargetNpc(roomRuntime, dto) != null) {
            return true;
        }
        String actionType = firstNonBlank(dto.getActionType(), "SPEAK");
        if (!"SPEAK".equalsIgnoreCase(actionType)) {
            return true;
        }
        return containsInvestigationHint(dto.getContent());
    }

    private RoleProfile resolveTargetNpc(RoomRuntime roomRuntime, SessionActionCreateDTO dto) {
        if (roomRuntime == null || roomRuntime.npcRoles.isEmpty()) {
            return null;
        }
        RoleProfile explicitTarget = resolveExplicitTargetNpc(roomRuntime, dto);
        if (explicitTarget != null) {
            return explicitTarget;
        }
        RoleProfile relevantTarget = resolveRelevantTargetNpc(roomRuntime, dto);
        if (relevantTarget != null) {
            return relevantTarget;
        }
        String actionType = dto == null ? "SPEAK" : firstNonBlank(dto.getActionType(), "SPEAK");
        String content = dto == null ? "" : firstNonBlank(dto.getContent());
        if (!"SPEAK".equalsIgnoreCase(actionType) || containsInvestigationHint(content)) {
            return roomRuntime.npcRoles.get(0);
        }
        return null;
    }

    private RoleProfile resolveExplicitTargetNpc(RoomRuntime roomRuntime, SessionActionCreateDTO dto) {
        if (roomRuntime == null || roomRuntime.npcRoles.isEmpty()) {
            return null;
        }
        if (dto != null && dto.getTargetRoleId() != null) {
            for (RoleProfile npcRole : roomRuntime.npcRoles) {
                if (Objects.equals(dto.getTargetRoleId(), npcRole.roleId)) {
                    return npcRole;
                }
            }
        }
        String content = dto == null ? "" : firstNonBlank(dto.getContent());
        if (content.isBlank()) {
            return null;
        }
        for (RoleProfile npcRole : roomRuntime.npcRoles) {
            if (!isBlank(npcRole.roleName) && content.contains(npcRole.roleName)) {
                return npcRole;
            }
        }
        return null;
    }

    private RoleProfile resolveRelevantTargetNpc(RoomRuntime roomRuntime, SessionActionCreateDTO dto) {
        if (roomRuntime == null || roomRuntime.npcRoles.isEmpty() || dto == null || isBlank(dto.getContent())) {
            return null;
        }
        String content = firstNonBlank(dto.getContent());
        RoleProfile bestRole = null;
        int bestScore = 0;
        for (RoleProfile npcRole : roomRuntime.npcRoles) {
            int score = scoreNpcRelevance(content, npcRole);
            if (score > bestScore) {
                bestScore = score;
                bestRole = npcRole;
            }
        }
        return bestScore > 0 ? bestRole : null;
    }

    private int scoreNpcRelevance(String content, RoleProfile npcRole) {
        if (npcRole == null || isBlank(content)) {
            return 0;
        }
        String profileText = String.join(" ",
                firstNonBlank(npcRole.roleName),
                firstNonBlank(npcRole.publicSetting),
                firstNonBlank(npcRole.privateSetting),
                firstNonBlank(npcRole.speakingStyle),
                String.join(" ", npcRole.goals == null ? List.<String>of() : npcRole.goals),
                String.join(" ", npcRole.taboos == null ? List.<String>of() : npcRole.taboos)
        );
        int score = 0;
        for (String keyword : NPC_RELEVANCE_KEYWORDS) {
            if (content.contains(keyword) && profileText.contains(keyword)) {
                score += keyword.length() >= 3 ? 2 : 1;
            }
        }
        if (!isBlank(npcRole.roleName) && content.contains(npcRole.roleName)) {
            score += 100;
        }
        return score;
    }

    private NpcRespondRequestDTO buildNpcRespondRequest(
            SessionContextVO session,
            RoomRuntime roomRuntime,
            RoleProfile actorRole,
            SessionActionCreateDTO dto
    ) {
        RoleProfile targetNpc = resolveTargetNpc(roomRuntime, dto);
        Long viewerUserId = currentUserId();
        Long playerId = viewerUserId != null ? viewerUserId : dto.getActorId();
        String actionType = firstNonBlank(dto.getActionType(), "SPEAK");
        String content = firstNonBlank(dto.getContent());

        NpcRespondRequestDTO requestDTO = new NpcRespondRequestDTO();
        requestDTO.setSessionId(session.getSessionId());
        requestDTO.setRoomId(session.getRoomId());
        requestDTO.setScriptId(session.getScriptId());
        requestDTO.setScriptVersionId(resolveScriptVersionId(session.getScriptId()));
        requestDTO.setNpcRoleId(targetNpc == null ? null : targetNpc.roleId);
        requestDTO.setRoleId(targetNpc == null ? null : targetNpc.roleId);
        requestDTO.setPlayerId(playerId);
        requestDTO.setCurrentStageId(session.getCurrentStageId());
        requestDTO.setVisibleClues(buildVisibleCluePayload(session.getVisibleClues()));
        requestDTO.setRecentEvents(session.getRecentEvents().stream()
                .map(SessionContextVO.RecentEvent::getSummary)
                .toList());
        requestDTO.setUserInput(content);

        Map<String, Object> playerAction = new LinkedHashMap<>();
        playerAction.put("actionType", actionType);
        playerAction.put("content", content);
        if (actorRole != null) {
            playerAction.put("actorRoleId", actorRole.roleId);
            playerAction.put("actorRoleName", actorRole.roleName);
        }
        if (playerId != null) {
            playerAction.put("playerId", playerId);
        }
        if (!isBlank(dto.getClientActionId())) {
            playerAction.put("clientActionId", dto.getClientActionId());
        }
        if (!isBlank(dto.getClientRequestId())) {
            playerAction.put("clientRequestId", dto.getClientRequestId());
        }
        requestDTO.setPlayerAction(playerAction);

        Map<String, Object> hardState = new LinkedHashMap<>();
        hardState.put("currentStageId", session.getCurrentStageId());
        hardState.put("currentStageName", session.getCurrentStageName());
        hardState.put("sessionStatus", session.getSessionStatus());
        hardState.put("visibleClues", buildVisibleCluePayload(session.getVisibleClues()));
        hardState.put("branchState", buildBranchState(roomRuntime, session.getCurrentStageId(), session.getCurrentStageName()));
        if (actorRole != null) {
            hardState.put("selfRoleId", actorRole.roleId);
            hardState.put("selfRoleName", actorRole.roleName);
            hardState.put("selfRoleProfile", buildRoleProfilePayload(actorRole));
        }
        if (targetNpc != null) {
            hardState.put("targetNpcRoleId", targetNpc.roleId);
            hardState.put("targetNpcRoleName", targetNpc.roleName);
            hardState.put("targetNpcProfile", buildRoleProfilePayload(targetNpc));
        }
        requestDTO.setHardState(hardState);

        requestDTO.setRecentContext(session.getRecentEvents().stream().map(event -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("eventId", event.getEventId());
            item.put("summary", event.getSummary());
            item.put("occurredAt", String.valueOf(event.getOccurredAt()));
            return item;
        }).toList());

        Map<String, Object> retrievalPolicy = new LinkedHashMap<>();
        retrievalPolicy.put("mode", inferRetrievalMode(actionType, content));
        requestDTO.setRetrievalPolicy(retrievalPolicy);

        Map<String, Object> outputConstraint = new LinkedHashMap<>();
        outputConstraint.put("responseMode", "TEXT");
        outputConstraint.put("provider", "qwen");
        if (targetNpc != null && !isBlank(targetNpc.roleName)) {
            outputConstraint.put("npcRoleName", targetNpc.roleName);
        }
        if (targetNpc != null && !isBlank(targetNpc.speakingStyle)) {
            outputConstraint.put("speakingStyle", targetNpc.speakingStyle);
        }
        requestDTO.setOutputConstraint(outputConstraint);
        return requestDTO;
    }

    private Map<String, Object> buildRoleProfilePayload(RoleProfile roleProfile) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("roleId", roleProfile.roleId);
        profile.put("roleName", roleProfile.roleName);
        profile.put("roleType", roleProfile.roleType);
        profile.put("camp", roleProfile.camp);
        profile.put("publicSetting", roleProfile.publicSetting);
        profile.put("privateSetting", roleProfile.privateSetting);
        profile.put("speakingStyle", roleProfile.speakingStyle);
        profile.put("goals", roleProfile.goals == null ? List.of() : roleProfile.goals);
        profile.put("taboos", roleProfile.taboos == null ? List.of() : roleProfile.taboos);
        return profile;
    }

    private String inferRetrievalMode(String actionType, String content) {
        if ("INSPECT".equalsIgnoreCase(actionType) || "USE_CLUE".equalsIgnoreCase(actionType)) {
            return "CLUE_QUERY";
        }
        return containsInvestigationHint(content) ? "CLUE_QUERY" : "DIALOGUE";
    }

    private NpcResponseVO buildSilentNpcResponse(SessionActionCreateDTO dto) {
        NpcResponseVO response = new NpcResponseVO();
        response.setAccepted(Boolean.TRUE);
        response.setRequestId(firstNonBlank(dto.getClientActionId(), dto.getClientRequestId()));
        response.setResponseMode("TEXT");
        response.setReplyText("");
        response.setNpcReplies(List.of());
        response.setMemoryWrites(List.of());
        response.setSettlementReady(Boolean.FALSE);
        return response;
    }

    private List<MatchTicketRuntime> resolveGroupMembers(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        List<MatchTicketRuntime> members = new ArrayList<>();
        if (group != null) {
            for (Long ticketId : group.memberTicketIds) {
                MatchTicketRuntime memberRuntime = ticketRuntimeMap.get(ticketId);
                if (memberRuntime != null) {
                    members.add(memberRuntime);
                }
            }
        }
        if (members.stream().noneMatch(item -> item.ticketId == runtime.ticketId)) {
            members.add(runtime);
        }
        members.sort(Comparator
                .comparing((MatchTicketRuntime item) -> item.enqueueTime)
                .thenComparingLong(item -> item.ticketId));
        return members;
    }

    private RoomRuntime buildRoomRuntime(
            long roomId,
            long sessionId,
            MatchTicketRuntime runtime,
            List<MatchTicketRuntime> groupMembers
    ) {
        Long scriptVersionId = resolveScriptVersionId(runtime.scriptId);
        List<RoleProfile> roleProfiles = resolveRoleProfiles(runtime);
        List<RoleProfile> playerRoles = roleProfiles.stream()
                .filter(role -> !"AI_NPC".equalsIgnoreCase(role.roleType))
                .toList();
        List<RoleProfile> npcRoles = roleProfiles.stream()
                .filter(role -> "AI_NPC".equalsIgnoreCase(role.roleType))
                .toList();

        if (playerRoles.isEmpty()) {
            playerRoles = buildFallbackRoleProfiles(Math.max(1, groupMembers.size())).stream()
                    .filter(role -> !"AI_NPC".equalsIgnoreCase(role.roleType))
                    .toList();
        }
        if (npcRoles.isEmpty()) {
            npcRoles = buildFallbackRoleProfiles(Math.max(1, groupMembers.size())).stream()
                    .filter(role -> "AI_NPC".equalsIgnoreCase(role.roleType))
                    .toList();
        }

        List<PlayerSeatAssignment> assignments = new ArrayList<>();
        for (int index = 0; index < groupMembers.size(); index++) {
            MatchTicketRuntime memberRuntime = groupMembers.get(index);
            RoleProfile roleProfile = index < playerRoles.size()
                    ? playerRoles.get(index)
                    : buildFallbackPlayerRole(index + 1);
            memberRuntime.roomId = roomId;
            memberRuntime.candidateRoomId = roomId;
            memberRuntime.candidateSessionId = sessionId;
            assignments.add(new PlayerSeatAssignment(
                    memberRuntime.playerUserId,
                    memberRuntime.ticketId,
                    roleProfile,
                    firstNonBlank(memberRuntime.playerDisplayName, "玩家" + (index + 1)),
                    firstNonBlank(memberRuntime.playerAvatar)
            ));
        }

        PlotRuntime plotRuntime = resolvePlotRuntime(scriptVersionId);
        List<OpeningContextVO.VisibleClue> openingClues = buildOpeningClues(plotRuntime);
        List<SessionContextVO.VisibleClue> sessionClues = buildSessionSeedClues(plotRuntime);
        String openingNarrative = buildOpeningNarrative(assignments, npcRoles, plotRuntime);
        String currentStageName = plotRuntime.stageName(STAGE_OPENING, "夜巡导入");

        return new RoomRuntime(
                roomId,
                sessionId,
                runtime.scriptId,
                scriptVersionId,
                "PREPARING",
                "PLAYING",
                openingNarrative,
                STAGE_OPENING,
                currentStageName,
                playerRoles,
                npcRoles,
                assignments,
                openingClues,
                sessionClues,
                plotRuntime
        );
    }

    private String buildOpeningNarrative(
            List<PlayerSeatAssignment> assignments,
            List<RoleProfile> npcRoles,
            PlotRuntime plotRuntime
    ) {
        String persistedSummary = plotRuntime.stageSummary(STAGE_OPENING);
        if (!isBlank(persistedSummary)) {
            List<String> playerNames = assignments.stream()
                    .map(assignment -> assignment.roleProfile.roleName)
                    .toList();
            return persistedSummary + " 当前入局角色：" + String.join(" / ", playerNames) + "。";
        }
        List<String> playerNames = assignments.stream()
                .map(assignment -> assignment.roleProfile.roleName)
                .toList();
        String npcName = npcRoles.isEmpty() ? "更夫" : npcRoles.get(0).roleName;
        return "匹配已完成，本轮玩家将以「" + String.join(" / ", playerNames)
                + "」的身份进入夜巡开局。先从 " + npcName + " 的口供与夜巡木牌展开调查，每位玩家都掌握不同的私密信息。";
    }

    private List<RoleProfile> resolveRoleProfiles(MatchTicketRuntime runtime) {
        if (persistenceEnabled() && larpScriptRoleMapper != null) {
            LarpScript script = larpScriptMapper.selectOneById(runtime.scriptId);
            Long versionId = script == null ? null : script.getCurrentVersionId();
            if (versionId != null) {
                List<RoleProfile> fromStorage = larpScriptRoleMapper.selectByVersionId(versionId).stream()
                        .map(this::toRoleProfile)
                        .toList();
                if (!fromStorage.isEmpty()) {
                    return fromStorage;
                }
            }
        }
        return buildFallbackRoleProfiles(Math.max(1, runtime.playerCountMin));
    }

    private PlotRuntime resolvePlotRuntime(Long scriptVersionId) {
        if (scriptVersionId == null || larpPlotNodeMapper == null) {
            return PlotRuntime.empty();
        }
        List<LarpPlotNode> plotNodes = larpPlotNodeMapper.selectByVersionId(scriptVersionId);
        if (plotNodes.isEmpty()) {
            return PlotRuntime.empty();
        }
        List<LarpPlotBranch> plotBranches = larpPlotBranchMapper == null
                ? List.of()
                : larpPlotBranchMapper.selectByVersionId(scriptVersionId);
        List<LarpPlotClue> plotClues = larpPlotClueMapper == null
                ? List.of()
                : larpPlotClueMapper.selectByVersionId(scriptVersionId);
        return PlotRuntime.fromStorage(plotNodes, plotBranches, plotClues);
    }

    private List<OpeningContextVO.VisibleClue> buildOpeningClues(PlotRuntime plotRuntime) {
        List<OpeningContextVO.VisibleClue> clues = plotRuntime.cluesFor(STAGE_OPENING).stream()
                .map(clue -> buildVisibleClue(clue.clueId, clue.title, "VISIBLE"))
                .toList();
        if (!clues.isEmpty()) {
            return clues;
        }
        return List.of(buildVisibleClue("night-watch-token", "夜巡木牌", "VISIBLE"));
    }

    private List<SessionContextVO.VisibleClue> buildSessionSeedClues(PlotRuntime plotRuntime) {
        List<SessionContextVO.VisibleClue> clues = plotRuntime.cluesFor(STAGE_OPENING).stream()
                .map(clue -> buildSessionClue(clue.clueId, clue.title, "VISIBLE"))
                .toList();
        if (!clues.isEmpty()) {
            return clues;
        }
        return List.of(buildSessionClue("night-watch-token", "夜巡木牌", "VISIBLE"));
    }

    private Map<String, Object> buildBranchState(
            RoomRuntime roomRuntime,
            String currentStageId,
            String currentStageName
    ) {
        Map<String, Object> branchState = new LinkedHashMap<>();
        branchState.put("currentStageId", currentStageId);
        branchState.put("currentStageName", firstNonBlank(currentStageName, roomRuntime == null ? null : roomRuntime.currentStageName));
        if (roomRuntime == null) {
            branchState.put("availableTriggerRules", List.of());
            branchState.put("nextNodeCodes", List.of());
            return branchState;
        }
        PlotStageRuntime currentStage = roomRuntime.plotRuntime.stageForRuntimeId(currentStageId);
        if (currentStage != null) {
            branchState.put("currentNodeCode", currentStage.nodeCode);
            branchState.put("currentNodeType", currentStage.nodeType);
            branchState.put("stageSummary", currentStage.summary);
        }
        List<PlotBranchRuntime> outgoingBranches = roomRuntime.plotRuntime.branchesFrom(currentStageId);
        branchState.put("availableTriggerRules", outgoingBranches.stream()
                .map(branch -> firstNonBlank(branch.triggerRule, branch.branchTitle))
                .filter(rule -> !rule.isBlank())
                .toList());
        branchState.put("nextNodeCodes", outgoingBranches.stream()
                .map(branch -> branch.toNodeCode)
                .filter(code -> !isBlank(code))
                .toList());
        return branchState;
    }

    private RoleProfile toRoleProfile(LarpScriptRole source) {
        String roleType = normalizeRuntimeRoleType(source);
        return new RoleProfile(
                stableRoleId(firstNonBlank(source.getRoleCode(), source.getRoleName()), 2000L),
                firstNonBlank(source.getRoleName(), "待命角色"),
                roleType,
                resolveRoleCamp(source.getRoleName(), roleType),
                firstNonBlank(source.getPublicSetting()),
                firstNonBlank(source.getPrivateSetting()),
                firstNonBlank(source.getSpeakingStyle()),
                splitList(source.getGoalsJson()),
                splitList(source.getTaboosJson())
        );
    }

    private String normalizeRuntimeRoleType(LarpScriptRole source) {
        String rawRoleType = source == null ? "" : firstNonBlank(source.getRoleType());
        if (source != null && source.getNpcEnabled() != null && source.getNpcEnabled() == 1) {
            return "AI_NPC";
        }
        if ("NPC".equalsIgnoreCase(rawRoleType) || "AI_NPC".equalsIgnoreCase(rawRoleType)) {
            return "AI_NPC";
        }
        return "PLAYER";
    }

    private List<RoleProfile> buildFallbackRoleProfiles(int playerCount) {
        List<RoleProfile> roles = new ArrayList<>();
        roles.add(new RoleProfile(
                2001L,
                "裴砚书",
                "PLAYER",
                "查明真相阵营",
                "新任巡夜录事，奉命核对更房口供与城门巡牌。",
                "你暗中知道昨夜有人调换过账房的值夜册，不愿让同伴立刻察觉。",
                "说话克制、先陈证据后下结论。",
                List.of("核实血迹木牌来源", "确认值夜册是否被人做手脚"),
                List.of("不要率先暴露你提前见过账册残页")
        ));
        roles.add(new RoleProfile(
                2002L,
                "沈观澜",
                "PLAYER",
                "查明真相阵营",
                "资深巡城差役，熟悉夜巡路线与城门更替时辰。",
                "你曾在案发前见过一名形迹可疑的账房杂役，但还没决定是否公开。",
                "说话直接，偏重时间线和现场细节。",
                List.of("拼出案发前后的巡更时间线", "试探同伴是否隐瞒线索"),
                List.of("不要轻易提起你看见过可疑杂役")
        ));
        if (playerCount >= 3) {
            roles.add(new RoleProfile(
                    2003L,
                    "谢清词",
                    "PLAYER",
                    "灭证保身阵营",
                    "掌管灯会名册的文书，熟悉往来人员记录。",
                    "你私下修改过一份出入登记，只想先确认是否会牵连自己。",
                    "说话温和，但会反复确认细节。",
                    List.of("核对灯会名册中的异常访客", "避免自己改动名册的事过早曝光"),
                    List.of("不要主动承认你碰过出入登记")
            ));
        }
        if (playerCount >= 4) {
            roles.add(new RoleProfile(
                    2004L,
                    "陆沉舟",
                    "PLAYER",
                    "查明真相阵营",
                    "账房外调来的协查书吏，擅长辨认账目和封签。",
                    "你发现过封签被重贴的痕迹，但担心牵出旧案。",
                    "说话冷静，善于从账目推断人际关系。",
                    List.of("确认账册缺页与血迹的关联", "判断是谁有机会重贴封签"),
                    List.of("不要直接说出你怀疑的旧案关联人")
            ));
        }
        while (roles.stream().filter(role -> "PLAYER".equalsIgnoreCase(role.roleType)).count() < playerCount) {
            roles.add(buildFallbackPlayerRole((int) roles.stream()
                    .filter(role -> "PLAYER".equalsIgnoreCase(role.roleType))
                    .count() + 1));
        }

        roles.add(new RoleProfile(
                3001L,
                "更夫",
                "AI_NPC",
                "场景见证阵营",
                "负责报更和夜巡交接，掌握第一手口供。",
                "",
                "谨慎、碎片化作答，只在证据被点中时透露关键信息。",
                List.of(),
                List.of("不要凭空补全未被证实的事实")
        ));
        roles.add(new RoleProfile(
                3002L,
                "掌灯侍女",
                "AI_NPC",
                "场景见证阵营",
                "负责灯会前的掌灯与内院往来，熟悉人物关系。",
                "",
                "观察细致，偏重人物互动与情绪变化。",
                List.of(),
                List.of("不要越权确认案情结论")
        ));
        roles.add(new RoleProfile(
                3003L,
                "账房老仆",
                "AI_NPC",
                "场景见证阵营",
                "长期守着账房门口，了解账册和钥匙去向。",
                "",
                "慢条斯理，只有被具体追问时才补充关键细节。",
                List.of(),
                List.of("不要主动泄露未被问到的账目秘密")
        ));
        return roles;
    }

    private RoleProfile buildFallbackPlayerRole(int seatNo) {
        long roleId = 2000L + seatNo;
        return new RoleProfile(
                roleId,
                "协查角色" + seatNo,
                "PLAYER",
                "待确认阵营",
                "参与本轮夜巡协查，负责补充不同视角的现场信息。",
                "你掌握一条尚未公开的旁证，需要判断何时公开最合适。",
                "先观察，再给出判断。",
                List.of("整理自己视角下的异常点", "在关键节点公开保留线索"),
                List.of("不要在没有证据时给出绝对结论")
        );
    }

    private Long resolveScriptVersionId(Long scriptId) {
        if (scriptId == null) {
            return null;
        }
        if (persistenceEnabled()) {
            LarpScript script = larpScriptMapper.selectOneById(scriptId);
            if (script != null && script.getCurrentVersionId() != null) {
                return script.getCurrentVersionId();
            }
        }
        return scriptId * 10;
    }

    private long stableRoleId(String seed, long fallbackBase) {
        String normalized = firstNonBlank(seed);
        if (!normalized.isBlank()) {
            return Math.abs((long) normalized.hashCode()) + fallbackBase;
        }
        return fallbackBase;
    }

    private List<String> splitList(String value) {
        String normalized = firstNonBlank(value);
        if (normalized.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String item : normalized.split("；")) {
            String trimmed = firstNonBlank(item);
            if (!trimmed.isBlank()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private boolean containsInvestigationHint(String content) {
        String normalized = firstNonBlank(content);
        return normalized.contains("线索")
                || normalized.contains("木牌")
                || normalized.contains("血")
                || normalized.contains("账房")
                || normalized.contains("证据")
                || normalized.contains("调查")
                || normalized.contains("询问")
                || normalized.contains("更夫");
    }

    private boolean containsConfrontationHint(String content) {
        String normalized = firstNonBlank(content);
        return normalized.contains("对质")
                || normalized.contains("祠堂")
                || normalized.contains("真相")
                || normalized.contains("指认")
                || normalized.contains("站队")
                || normalized.contains("灭证")
                || normalized.contains("账册")
                || normalized.contains("残页")
                || normalized.contains("登记");
    }

    private String resolveRoleCamp(String roleName, String roleType) {
        if ("AI_NPC".equalsIgnoreCase(roleType)) {
            return "场景见证阵营";
        }
        String normalizedRoleName = firstNonBlank(roleName);
        if ("谢清词".equals(normalizedRoleName)) {
            return "灭证保身阵营";
        }
        if (!normalizedRoleName.isBlank()) {
            return "查明真相阵营";
        }
        return "待确认阵营";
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
        return appendTimeline(sessionId, eventType, speakerType, summary, null, null, "", "", "");
    }

    private SessionTimelineItemVO appendTimeline(
            Long sessionId,
            String eventType,
            String speakerType,
            String summary,
            Long speakerUserId,
            Long speakerRoleId,
            String speakerDisplayName,
            String speakerRoleName,
            String speakerAvatar
    ) {
        SessionTimelineItemVO itemVO = new SessionTimelineItemVO();
        itemVO.setId(eventIdSequence.incrementAndGet());
        itemVO.setEventType(eventType);
        itemVO.setSpeakerType(speakerType);
        itemVO.setSpeakerUserId(speakerUserId);
        itemVO.setSpeakerRoleId(speakerRoleId);
        itemVO.setSpeakerDisplayName(firstNonBlank(speakerDisplayName));
        itemVO.setSpeakerRoleName(firstNonBlank(speakerRoleName));
        itemVO.setSpeakerAvatar(firstNonBlank(speakerAvatar));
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

    private ScriptCardVO toScriptCard(LarpScript script) {
        ScriptCardVO vo = new ScriptCardVO();
        vo.setId(script.getId());
        vo.setScriptId(script.getId());
        vo.setTitle(script.getTitle());
        vo.setTheme(script.getTheme());
        vo.setWorldType(script.getWorldType());
        vo.setPlayerCountMin(script.getPlayerCountMin());
        vo.setPlayerCountMax(script.getPlayerCountMax());
        vo.setExpectedDurationMinutes(script.getExpectedDurationMinutes());
        boolean isReleased = "RELEASED".equalsIgnoreCase(script.getPublishStatus());
        vo.setMatchAvailability(isReleased);
        vo.setPublishStatus(firstNonBlank(script.getPublishStatus(), "DRAFT"));
        vo.setCurrentVersionId(script.getCurrentVersionId());
        vo.setUpdateTime(script.getUpdateTime());
        return vo;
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
        CandidateRoomGroup group = runtime.candidateGroupKey == null
                ? null
                : candidateRoomGroupMap.get(runtime.candidateGroupKey);
        vo.setId(runtime.ticketId);
        vo.setTicketId(runtime.ticketId);
        vo.setScriptId(runtime.scriptId);
        vo.setStatus(runtime.status);
        vo.setMatchStatus(runtime.matchStatus);
        vo.setWaitStage(runtime.waitStage);
        vo.setRoomId(runtime.roomId);
        vo.setCandidateRoomId(runtime.candidateRoomId);
        vo.setCandidateSessionId(resolveCandidateSessionId(group, runtime));
        vo.setCurrentCandidateId(runtime.currentCandidateId);
        vo.setEnqueueTime(runtime.enqueueTime);
        vo.setWaitSeconds(Duration.between(runtime.enqueueTime, LocalDateTime.now()).toSeconds());
        vo.setEstimatedWaitSeconds(runtime.estimatedWaitSeconds);
        vo.setFallbackSuggestion(runtime.fallbackSuggestion);
        vo.setRequiredPlayerCount(resolveRequiredPlayerCount(group, runtime));
        vo.setCurrentPlayerCount(resolveCurrentPlayerCount(group, runtime));
        vo.setConfirmedPlayerCount(resolveConfirmedPlayerCount(group));
        vo.setCurrentPlayerConfirmed(runtime.confirmedEntry);
        vo.setLastUpdatedAt(runtime.lastUpdatedAt);
        vo.setCancelledAt(runtime.cancelledAt);
        vo.setSuggestions(runtime.suggestions == null ? List.of() : runtime.suggestions);
        return vo;
    }

    private Long resolveCandidateSessionId(CandidateRoomGroup group, MatchTicketRuntime runtime) {
        if (runtime.candidateSessionId != null) {
            return runtime.candidateSessionId;
        }
        Long groupSessionId = resolveGroupSessionId(group);
        if (groupSessionId != null) {
            return groupSessionId;
        }
        Long roomId = runtime.candidateRoomId != null ? runtime.candidateRoomId : runtime.roomId;
        if (roomId == null) {
            return null;
        }
        RoomRuntime roomRuntime = roomRuntimeMap.get(roomId);
        return roomRuntime == null ? null : roomRuntime.sessionId;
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

    protected Long currentUserId() {
        try {
            return LoginUtils.getUserId();
        } catch (Exception ignored) {
            return null;
        }
    }

    protected BaseUserInfo currentUserInfo() {
        try {
            return LoginUtils.getUserInfo();
        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String firstNonBlank(String value) {
        return value == null ? "" : value.trim();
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

    private String firstNonBlank(String first, String second, String third, String fallback) {
        return firstNonBlank(firstNonBlank(first, second), third, fallback);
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

    private <T> Page<T> pageLatestRecords(List<T> records, PageQuery query) {
        long pageNum = query == null || query.getPageNum() <= 0 ? 1L : query.getPageNum();
        long pageSize = query == null || query.getPageSize() <= 0 ? 10L : query.getPageSize();
        long total = records.size();
        long toOffset = Math.max(0L, total - (pageNum - 1) * pageSize);
        int toIndex = (int) Math.min(total, toOffset);
        int fromIndex = (int) Math.max(0L, toOffset - pageSize);
        List<T> pageRecords = fromIndex >= toIndex
                ? List.of()
                : new ArrayList<>(records.subList(fromIndex, toIndex));
        return new Page<>(pageRecords, pageNum, pageSize, total);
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

    private static final class CandidateRoomGroup {
        final String groupKey;
        final String poolKey;
        final long scriptId;
        final int requiredPlayerCount;
        final boolean requiresConfirmation;
        volatile Long roomId;
        volatile OpeningContextVO openingContext;
        volatile SessionContextVO sessionContext;
        volatile String currentCandidateId;
        volatile int candidateRound;
        volatile boolean lockedForConfirmation;
        volatile Set<Long> memberTicketIds = ConcurrentHashMap.newKeySet();
        volatile Set<Long> confirmedTicketIds = ConcurrentHashMap.newKeySet();

        CandidateRoomGroup(String groupKey, String poolKey, long scriptId, int requiredPlayerCount, boolean requiresConfirmation) {
            this.groupKey = groupKey;
            this.poolKey = poolKey;
            this.scriptId = scriptId;
            this.requiredPlayerCount = requiredPlayerCount;
            this.requiresConfirmation = requiresConfirmation;
        }
    }

    private static final class RoomRuntime {
        private final long roomId;
        private final long sessionId;
        private final long scriptId;
        private final Long scriptVersionId;
        private final String roomStatus;
        private final String sessionStatus;
        private final String openingNarrative;
        private String currentStageId;
        private String currentStageName;
        private final List<RoleProfile> playerRoles;
        private final List<RoleProfile> npcRoles;
        private final List<PlayerSeatAssignment> playerAssignments;
        private final List<OpeningContextVO.VisibleClue> openingClues;
        private final List<SessionContextVO.VisibleClue> sessionClues;
        private final PlotRuntime plotRuntime;

        private RoomRuntime(
                long roomId,
                long sessionId,
                long scriptId,
                Long scriptVersionId,
                String roomStatus,
                String sessionStatus,
                String openingNarrative,
                String currentStageId,
                String currentStageName,
                List<RoleProfile> playerRoles,
                List<RoleProfile> npcRoles,
                List<PlayerSeatAssignment> playerAssignments,
                List<OpeningContextVO.VisibleClue> openingClues,
                List<SessionContextVO.VisibleClue> sessionClues,
                PlotRuntime plotRuntime
        ) {
            this.roomId = roomId;
            this.sessionId = sessionId;
            this.scriptId = scriptId;
            this.scriptVersionId = scriptVersionId;
            this.roomStatus = roomStatus;
            this.sessionStatus = sessionStatus;
            this.openingNarrative = openingNarrative;
            this.currentStageId = currentStageId;
            this.currentStageName = currentStageName;
            this.playerRoles = playerRoles;
            this.npcRoles = npcRoles;
            this.playerAssignments = playerAssignments;
            this.openingClues = openingClues;
            this.sessionClues = sessionClues;
            this.plotRuntime = plotRuntime;
        }

        private Long defaultViewerUserId() {
            return playerAssignments.isEmpty() ? null : playerAssignments.get(0).userId;
        }

        private String resolveStageName(String runtimeStageId, String fallback) {
            return plotRuntime.stageName(runtimeStageId, fallback);
        }
    }

    private record PlotStageRuntime(
            String runtimeStageId,
            String nodeCode,
            String nodeType,
            String stageName,
            String summary
    ) {
    }

    private record PlotClueRuntime(String runtimeStageId, String clueId, String title) {
    }

    private record PlotBranchRuntime(
            String runtimeStageId,
            String fromNodeCode,
            String toNodeCode,
            String branchTitle,
            String triggerRule
    ) {
    }

    private record PlotBranchDecision(
            String toStageId,
            String toStageName,
            String toNodeCode,
            String branchTitle
    ) {
    }

    private record StageGuidanceSnapshot(
            String objective,
            String nextStepHint,
            List<String> suggestedActions,
            List<String> suggestedTargets,
            List<String> suggestedClues
    ) {
    }

    private enum SettlementProfile {
        NIGHT_WATCH,
        LAMP_CONTRACT,
        GENERIC
    }

    private static final class PlotRuntime {
        private static final PlotRuntime EMPTY = new PlotRuntime(
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of()
        );

        private final Map<String, PlotStageRuntime> stagesByRuntimeId;
        private final Map<String, PlotStageRuntime> stagesByNodeCode;
        private final Map<String, List<PlotClueRuntime>> cluesByRuntimeStageId;
        private final Map<String, List<PlotBranchRuntime>> branchesByRuntimeStageId;

        private PlotRuntime(
                Map<String, PlotStageRuntime> stagesByRuntimeId,
                Map<String, PlotStageRuntime> stagesByNodeCode,
                Map<String, List<PlotClueRuntime>> cluesByRuntimeStageId,
                Map<String, List<PlotBranchRuntime>> branchesByRuntimeStageId
        ) {
            this.stagesByRuntimeId = stagesByRuntimeId;
            this.stagesByNodeCode = stagesByNodeCode;
            this.cluesByRuntimeStageId = cluesByRuntimeStageId;
            this.branchesByRuntimeStageId = branchesByRuntimeStageId;
        }

        private static PlotRuntime empty() {
            return EMPTY;
        }

        private static PlotRuntime fromStorage(
                List<LarpPlotNode> nodes,
                List<LarpPlotBranch> branches,
                List<LarpPlotClue> clues
        ) {
            Map<String, PlotStageRuntime> stagesByRuntimeId = new LinkedHashMap<>();
            Map<String, PlotStageRuntime> stagesByNodeCode = new LinkedHashMap<>();

            for (LarpPlotNode node : nodes) {
                String runtimeStageId = resolveRuntimeStageId(node);
                PlotStageRuntime stage = new PlotStageRuntime(
                        runtimeStageId,
                        firstNonBlank(node.getNodeCode()),
                        firstNonBlank(node.getNodeType()),
                        resolveStageDisplayName(node),
                        firstNonBlank(node.getSummary(), node.getNodeTitle())
                );
                stagesByRuntimeId.putIfAbsent(runtimeStageId, stage);
                if (!stage.nodeCode().isBlank()) {
                    stagesByNodeCode.put(stage.nodeCode(), stage);
                }
            }

            Map<String, List<PlotClueRuntime>> cluesByRuntimeStageId = new LinkedHashMap<>();
            for (LarpPlotClue clue : clues) {
                PlotStageRuntime stage = resolveStage(clue.getRevealStageCode(), stagesByRuntimeId, stagesByNodeCode);
                if (stage == null) {
                    continue;
                }
                cluesByRuntimeStageId.computeIfAbsent(stage.runtimeStageId(), key -> new ArrayList<>())
                        .add(new PlotClueRuntime(
                                stage.runtimeStageId(),
                                firstNonBlank(clue.getClueCode(), clue.getClueTitle()),
                                firstNonBlank(clue.getClueTitle(), clue.getClueCode())
                        ));
            }

            Map<String, List<PlotBranchRuntime>> branchesByRuntimeStageId = new LinkedHashMap<>();
            for (LarpPlotBranch branch : branches) {
                PlotStageRuntime fromStage = resolveStage(branch.getFromNodeCode(), stagesByRuntimeId, stagesByNodeCode);
                if (fromStage == null) {
                    continue;
                }
                branchesByRuntimeStageId.computeIfAbsent(fromStage.runtimeStageId(), key -> new ArrayList<>())
                        .add(new PlotBranchRuntime(
                                fromStage.runtimeStageId(),
                                firstNonBlank(branch.getFromNodeCode()),
                                firstNonBlank(branch.getToNodeCode()),
                                firstNonBlank(branch.getBranchTitle()),
                                firstNonBlank(branch.getTriggerRule())
                        ));
            }

            return new PlotRuntime(
                    Map.copyOf(stagesByRuntimeId),
                    Map.copyOf(stagesByNodeCode),
                    immutableClueListMap(cluesByRuntimeStageId),
                    immutableBranchListMap(branchesByRuntimeStageId)
            );
        }

        private PlotStageRuntime stageForRuntimeId(String runtimeStageId) {
            return stagesByRuntimeId.get(runtimeStageId);
        }

        private PlotStageRuntime stageForNodeCode(String nodeCode) {
            return stagesByNodeCode.get(firstNonBlank(nodeCode));
        }

        private String stageName(String runtimeStageId, String fallback) {
            PlotStageRuntime stage = stageForRuntimeId(runtimeStageId);
            return stage == null ? fallback : stage.stageName();
        }

        private String stageSummary(String runtimeStageId) {
            PlotStageRuntime stage = stageForRuntimeId(runtimeStageId);
            return stage == null ? "" : stage.summary();
        }

        private List<PlotClueRuntime> cluesFor(String runtimeStageId) {
            return cluesByRuntimeStageId.getOrDefault(runtimeStageId, List.of());
        }

        private List<PlotBranchRuntime> branchesFrom(String runtimeStageId) {
            return branchesByRuntimeStageId.getOrDefault(runtimeStageId, List.of());
        }

        private static PlotStageRuntime resolveStage(
                String stageCode,
                Map<String, PlotStageRuntime> stagesByRuntimeId,
                Map<String, PlotStageRuntime> stagesByNodeCode
        ) {
            if (stageCode == null || stageCode.isBlank()) {
                return null;
            }
            PlotStageRuntime byNodeCode = stagesByNodeCode.get(stageCode);
            if (byNodeCode != null) {
                return byNodeCode;
            }
            return stagesByRuntimeId.get(stageCode);
        }

        private static Map<String, List<PlotClueRuntime>> immutableClueListMap(
                Map<String, List<PlotClueRuntime>> source
        ) {
            Map<String, List<PlotClueRuntime>> result = new LinkedHashMap<>();
            for (Map.Entry<String, List<PlotClueRuntime>> entry : source.entrySet()) {
                result.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            return Map.copyOf(result);
        }

        private static Map<String, List<PlotBranchRuntime>> immutableBranchListMap(
                Map<String, List<PlotBranchRuntime>> source
        ) {
            Map<String, List<PlotBranchRuntime>> result = new LinkedHashMap<>();
            for (Map.Entry<String, List<PlotBranchRuntime>> entry : source.entrySet()) {
                result.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            return Map.copyOf(result);
        }

        private static String resolveRuntimeStageId(LarpPlotNode node) {
            String nodeType = node == null || node.getNodeType() == null
                    ? ""
                    : node.getNodeType().trim().toUpperCase(Locale.ROOT);
            return switch (nodeType) {
                case "OPENING" -> STAGE_OPENING;
                case "INVESTIGATION" -> STAGE_INVESTIGATION;
                case "CONFRONTATION" -> STAGE_CONFRONTATION;
                case "ENDING" -> STAGE_ENDING;
                default -> {
                    Integer stageOrder = node == null ? null : node.getStageOrder();
                    if (stageOrder == null || stageOrder <= 1) {
                        yield STAGE_OPENING;
                    }
                    if (stageOrder == 2) {
                        yield STAGE_INVESTIGATION;
                    }
                    if (stageOrder == 3) {
                        yield STAGE_CONFRONTATION;
                    }
                    yield STAGE_ENDING;
                }
            };
        }

        private static String resolveStageDisplayName(
                LarpPlotNode node
        ) {
            String nodeTitle = firstNonBlank(node.getNodeTitle());
            if (!nodeTitle.isBlank() && nodeTitle.length() <= 12) {
                return nodeTitle;
            }
            String nodeType = firstNonBlank(node.getNodeType()).toUpperCase(Locale.ROOT);
            return switch (nodeType) {
                case "OPENING" -> "开场导入";
                case "INVESTIGATION" -> "调查追问";
                case "CONFRONTATION" -> "祠堂对质";
                case "ENDING" -> "结算收束";
                default -> {
                    String summary = firstNonBlank(node.getSummary(), node.getNodeTitle());
                    if (summary.isBlank()) {
                        yield "待确认阶段";
                    }
                    yield summary.length() > 12 ? summary.substring(0, 12) : summary;
                }
            };
        }

        private static String firstNonBlank(String... values) {
            if (values == null) {
                return "";
            }
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
            return "";
        }
    }

    private static final class PlayerSeatAssignment {
        private final Long userId;
        private final Long ticketId;
        private final RoleProfile roleProfile;
        private final String displayName;
        private final String avatar;

        private PlayerSeatAssignment(
                Long userId,
                Long ticketId,
                RoleProfile roleProfile,
                String displayName,
                String avatar
        ) {
            this.userId = userId;
            this.ticketId = ticketId;
            this.roleProfile = roleProfile;
            this.displayName = displayName;
            this.avatar = avatar;
        }
    }

    private record RoleProfile(
            Long roleId,
            String roleName,
            String roleType,
            String camp,
            String publicSetting,
            String privateSetting,
            String speakingStyle,
            List<String> goals,
            List<String> taboos
    ) {
    }

    private static final class MatchTicketRuntime {
        private long ticketId;
        private long scriptId;
        private Long playerUserId;
        private String playerDisplayName;
        private String playerAvatar;
        private String scriptTitle;
        private String theme;
        private String worldType;
        private int status;
        private String matchStatus;
        private int waitStage;
        private long pollCount;
        private Long roomId;
        private Long candidateRoomId;
        private Long candidateSessionId;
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
        private List<String> interestTags;
        private List<String> gamePreferences;
        private List<String> preferredRoleTags;
        private String teamMode;
        private Integer maxWaitSeconds;
        private String clientRequestId;
        private int playerCountMin;
        private int playerCountMax;
        private String matchPoolKey;
        private String candidateGroupKey;
        private boolean confirmedEntry;
    }
}
