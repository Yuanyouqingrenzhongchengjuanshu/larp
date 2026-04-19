package com.glowxq.triflow.business.larp.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowxq.common.core.common.enums.ErrorCodeEnum;
import com.glowxq.common.core.common.exception.common.ClientException;
import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LarpInternalAiServiceImpl implements LarpInternalAiService {

    private static final AtomicLong AI_TASK_SEQUENCE = new AtomicLong(3000L);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Value("${triflow.ai.larp.internal-base-url:http://127.0.0.1:8001}")
    private String aiServiceBaseUrl = "http://127.0.0.1:8001";

    @Value("${triflow.ai.larp.internal-service-token:dev-internal-token}")
    private String internalServiceToken = "dev-internal-token";

    @Value("${triflow.ai.larp.timeout-millis:60000}")
    private long timeoutMillis = 60000L;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10L))
            .build();

    @Override
    public AiAssistTaskVO creatorAssist(CreatorAiAssistRequestDTO dto) {
        AiAssistTaskVO remoteResult = requestCreatorAssist(dto);
        if (remoteResult != null && remoteResult.getSuggestions() != null && !remoteResult.getSuggestions().isEmpty()) {
            return remoteResult;
        }
        throw new ClientException(
                ErrorCodeEnum.AI_PROVIDER_UNAVAILABLE,
                "AI 创作服务暂不可用，请先启动本地 ai-service 并确认 Ollama 模型已加载。"
        );
    }

    @Override
    public NpcResponseVO npcRespond(NpcRespondRequestDTO dto) {
        NpcResponseVO remoteResult = requestNpcRespond(dto);
        if (remoteResult != null) {
            return remoteResult;
        }
        return fallbackNpcRespond(dto);
    }

    @Override
    public boolean upsertMemory(MemoryUpsertRequestDTO dto) {
        Boolean remoteResult = requestMemoryUpsert(dto);
        if (remoteResult != null) {
            return remoteResult;
        }
        return dto != null && !stringValue(dto.getSummaryText()).isBlank();
    }

    @Override
    public ConsistencyCheckVO checkConsistency(ConsistencyCheckRequestDTO dto) {
        ConsistencyCheckVO remoteResult = requestConsistencyCheck(dto);
        if (remoteResult != null) {
            return remoteResult;
        }
        return fallbackConsistencyCheck(dto);
    }

    private AiAssistTaskVO fallbackCreatorAssist(CreatorAiAssistRequestDTO dto) {
        String assistType = firstNonBlank(dto.getAssistType(), dto.getTaskType(), "REWRITE_SETTING");
        String worldType = firstNonBlank(dto.getWorldType(), "待确认");
        String sourceText = firstNonBlank(dto.getSourceText(), dto.getPrompt());
        String instruction = firstNonBlank(dto.getInstruction(), dto.getPrompt());

        List<String> suggestions;
        if ("EXPAND_BRANCH".equalsIgnoreCase(assistType)) {
            suggestions = buildBranchSuggestions(sourceText, instruction);
        } else {
            suggestions = buildRewriteSuggestions(sourceText, instruction);
        }

        List<String> riskNotes = new ArrayList<>();
        String constraintText = dto.getConstraintProfile() == null ? "" : String.join("；", dto.getConstraintProfile());
        String riskSource = sourceText + instruction + constraintText;
        if (riskSource.contains("礼制") || riskSource.contains("祠堂")) {
            riskNotes.add("涉及祠堂对质，建议补充礼制依据。");
        }
        if (worldType.isBlank() || "待确认".equals(worldType)) {
            riskNotes.add("世界观边界待确认，建议补充时代与礼法约束。");
        }

        AiAssistTaskVO vo = new AiAssistTaskVO();
        vo.setTaskId(AI_TASK_SEQUENCE.incrementAndGet());
        vo.setAssistType(assistType);
        vo.setStatus("SUCCESS");
        vo.setPreviewText(suggestions.getFirst());
        vo.setSuggestions(suggestions);
        vo.setRiskNotes(riskNotes);
        vo.setOperationMode(readOperationMode(dto));
        return vo;
    }

    private NpcResponseVO fallbackNpcRespond(NpcRespondRequestDTO dto) {
        Map<String, Object> playerAction = dto.getPlayerAction() == null ? Map.of() : dto.getPlayerAction();
        Map<String, Object> hardState = dto.getHardState() == null ? Map.of() : dto.getHardState();
        Map<String, Object> retrievalPolicy = dto.getRetrievalPolicy() == null ? Map.of() : dto.getRetrievalPolicy();
        Map<String, Object> outputConstraint = dto.getOutputConstraint() == null ? Map.of() : dto.getOutputConstraint();

        String input = firstNonBlank(
                stringValue(playerAction.get("content")),
                stringValue(playerAction.get("text"))
        );
        String stageId = stringValue(hardState.get("currentStageId"));
        String stageName = firstNonBlank(stringValue(hardState.get("currentStageName")), stageId, "当前局势");
        String focusClue = firstNonBlank(resolveFallbackFocusClue(hardState), "现有线索");
        String retrievalMode = stringValue(retrievalPolicy.get("mode")).toUpperCase(Locale.ROOT);
        String actionType = stringValue(playerAction.get("actionType")).toUpperCase(Locale.ROOT);
        boolean useClue = "USE_CLUE".equals(actionType);
        boolean npcScopeQuestion = containsNpcScopeQuestion(input);
        boolean voiceCheck = containsVoiceCheck(input);
        boolean pushback = containsPushback(input);
        boolean progressRequest = containsProgressHint(input);
        boolean investigate = useClue
                || "INSPECT".equals(actionType)
                || containsInvestigationHint(input)
                || "CLUE_QUERY".equals(retrievalMode);
        String npcRoleName = firstNonBlank(
                stringValue(outputConstraint.get("npcRoleName")),
                stringValue(hardState.get("targetNpcRoleName")),
                "更夫"
        );

        String replyText;
        if (npcScopeQuestion) {
            replyText = "此刻我只守着自己这一段口供。旁人的话，须拿" + focusClue + "当面去逼，他们才会露出破绽。";
        } else if (voiceCheck) {
            replyText = "听得见。可今夜不是比谁嗓门高，话得扣在" + focusClue + "上，旁人才接得住，也躲不开。";
        } else if (pushback) {
            replyText = "我不敢教你做事。只是" + stageName + "里证据还薄，若没有" + focusClue + "压住，谁开口都像是在试探。";
        } else if (useClue) {
            replyText = "这件线索既已摆到明面上，便不能只看物件本身。若要逼近真相，须把它和今夜口供逐条并看。";
        } else if (progressRequest) {
            replyText = "此刻若想再往前推，不妨先把夜巡木牌与更房口供冲突并着查，先对时序，再比说法。";
        } else if ("掌灯侍女".equals(npcRoleName)) {
            replyText = investigate
                    ? "昨夜内院灯影晃得厉害，我只记得有人在账房外停留片刻，神色十分不安。"
                    : "我只敢说自己见过几位来往人物，但没有证据前不敢乱指。";
        } else if ("账房老仆".equals(npcRoleName)) {
            replyText = investigate
                    ? "账房门封确有被重贴的痕迹，若要追查，最好先核对值夜册和钥匙去向。"
                    : "账房的规矩一向严，若无实证，我也不便多说旁人的不是。";
        } else if (investigate && "stage-opening".equals(stageId)) {
            replyText = "昨夜三更后，账房门角确有血迹木牌坠落，我只敢按眼前线索如实相告。";
        } else if (investigate) {
            replyText = "我记得这条线索，但若无新证据，也不敢擅断其背后真相。";
        } else {
            replyText = "今夜风紧，我只能依现有线索谨慎回话，暂不敢越过已知事实。";
        }

        NpcResponseVO.NpcReply npcReply = new NpcResponseVO.NpcReply();
        npcReply.setNpcRoleId(dto.getNpcRoleId() == null ? 3001L : dto.getNpcRoleId());
        npcReply.setRoleName(npcRoleName);
        npcReply.setReplyText(replyText);

        NpcResponseVO.MemoryWrite memoryWrite = new NpcResponseVO.MemoryWrite();
        memoryWrite.setMemoryType(resolveFallbackMemoryType(npcScopeQuestion, useClue, progressRequest, investigate));
        memoryWrite.setSummary(resolveFallbackMemorySummary(npcScopeQuestion, useClue, progressRequest, investigate, input));

        NpcResponseVO.SceneAction sceneAction = new NpcResponseVO.SceneAction();
        sceneAction.setActionType(resolveFallbackSceneActionType(npcScopeQuestion, useClue, progressRequest, investigate));
        sceneAction.setActionLabel(resolveFallbackSceneActionLabel(npcScopeQuestion, useClue, progressRequest, investigate));

        NpcResponseVO vo = new NpcResponseVO();
        vo.setRequestId("npc-" + dto.getSessionId() + "-" + System.nanoTime());
        vo.setAccepted(Boolean.TRUE);
        vo.setResponseMode("TEXT");
        vo.setReplyText(replyText);
        vo.setNextNodeId(investigate ? 2L : 1L);
        vo.setNpcReplies(List.of(npcReply));
        vo.setSceneAction(sceneAction);
        vo.setMemoryWrites(List.of(memoryWrite));
        vo.setSettlementReady(Boolean.FALSE);
        vo.setRiskLevel("LOW");
        return vo;
    }

    private ConsistencyCheckVO fallbackConsistencyCheck(ConsistencyCheckRequestDTO dto) {
        List<String> issues = new ArrayList<>();
        Map<String, Object> hardState = dto.getHardState() == null ? Map.of() : dto.getHardState();
        String sessionStatus = stringValue(hardState.get("sessionStatus")).toUpperCase(Locale.ROOT);
        String candidateReply = stringValue(dto.getCandidateReply());

        if (candidateReply.isBlank()) {
            issues.add("candidateReply 不能为空。");
        }
        if (List.of("ENDED", "FINISHED", "CLOSED", "已结束").contains(sessionStatus)) {
            issues.add("会话已结束，不应继续推进剧情。");
        }
        if (containsHiddenClue(candidateReply, hardState.get("hiddenClueNames"))) {
            issues.add("回复命中了未解锁线索，需回退为保守表达。");
        }

        boolean passed = issues.isEmpty();
        ConsistencyCheckVO vo = new ConsistencyCheckVO();
        vo.setPassed(passed);
        vo.setRiskFlag(passed ? "NONE" : "STATE_CONFLICT");
        vo.setIssues(issues);
        vo.setWarnings(issues);
        if (!passed) {
            vo.setSuggestedFallbackReply("按当前局势，此事我尚无确证，只能先依已公开线索谨慎作答。");
        }
        return vo;
    }

    private AiAssistTaskVO requestCreatorAssist(CreatorAiAssistRequestDTO dto) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("scriptId", stringValue(dto.getScriptId()));
            payload.put("scriptVersionId", stringValue(firstNonBlankId(dto.getScriptVersionId(), dto.getVersionId())));
            payload.put("assistType", firstNonBlank(dto.getAssistType(), dto.getTaskType(), "REWRITE_SETTING"));
            payload.put("worldType", firstNonBlank(dto.getWorldType(), "待确认"));
            payload.put("sourceText", firstNonBlank(dto.getSourceText(), dto.getPrompt()));
            payload.put("instruction", firstNonBlank(dto.getInstruction(), dto.getPrompt()));
            payload.put("constraints", dto.getConstraintProfile() == null ? List.of() : dto.getConstraintProfile());
            if (!stringValue(dto.getScene()).isBlank()) {
                payload.put("scene", dto.getScene());
            }
            if (dto.getContextPayload() != null && !dto.getContextPayload().isEmpty()) {
                payload.put("contextPayload", dto.getContextPayload());
            }
            Map<String, Object> result = postForMap("/internal/ai/creator-assist", payload);
            if (result == null) {
                return null;
            }

            List<String> suggestions = readStringList(result.get("suggestions"));
            AiAssistTaskVO vo = new AiAssistTaskVO();
            vo.setTaskId(AI_TASK_SEQUENCE.incrementAndGet());
            vo.setAssistType(firstNonBlank(dto.getAssistType(), dto.getTaskType(), "REWRITE_SETTING"));
            vo.setStatus("SUCCESS");
            vo.setPreviewText(suggestions.isEmpty() ? "" : suggestions.getFirst());
            vo.setSuggestions(suggestions);
            vo.setRiskNotes(buildRiskNotes(result));
            vo.setOperationMode(stringValue(result.get("operationMode")));
            vo.setStructuredPayload(readMap(result.get("structuredPayload")));
            return vo;
        } catch (Exception ignored) {
            return null;
        }
    }

    private NpcResponseVO requestNpcRespond(NpcRespondRequestDTO dto) {
        try {
            Map<String, Object> payload = Map.of(
                    "sessionId", stringValue(dto.getSessionId()),
                    "roomId", stringValue(dto.getRoomId()),
                    "scriptId", stringValue(dto.getScriptId()),
                    "scriptVersionId", stringValue(dto.getScriptVersionId()),
                    "npcRoleId", stringValue(dto.getNpcRoleId()),
                    "playerAction", dto.getPlayerAction() == null ? Map.of() : dto.getPlayerAction(),
                    "hardState", dto.getHardState() == null ? Map.of() : dto.getHardState(),
                    "recentContext", dto.getRecentContext() == null ? List.of() : dto.getRecentContext(),
                    "retrievalPolicy", dto.getRetrievalPolicy() == null ? Map.of() : dto.getRetrievalPolicy(),
                    "outputConstraint", dto.getOutputConstraint() == null ? Map.of() : dto.getOutputConstraint()
            );
            Map<String, Object> result = postForMap("/internal/ai/npc/respond", payload);
            if (result == null) {
                return null;
            }

            NpcResponseVO vo = new NpcResponseVO();
            vo.setAccepted(Boolean.TRUE);
            vo.setRequestId(stringValue(result.get("requestId")));
            vo.setResponseMode("TEXT");
            vo.setSettlementReady(Boolean.FALSE);
            String riskLevel = stringValue(result.get("riskFlag"));
            if (!riskLevel.isBlank()) {
                vo.setRiskLevel(riskLevel);
            }
            String riskNotice = stringValue(result.get("riskNotice"));
            if (!riskNotice.isBlank()) {
                vo.setRiskNotice(riskNotice);
            }

            NpcResponseVO.SceneAction sceneAction = new NpcResponseVO.SceneAction();
            Map<String, Object> rawSceneAction = readMap(result.get("sceneAction"));
            sceneAction.setActionType(stringValue(rawSceneAction.get("actionType")));
            sceneAction.setActionLabel(firstNonBlank(
                    stringValue(rawSceneAction.get("actionLabel")),
                    stringValue(rawSceneAction.get("reason"))
            ));
            vo.setSceneAction(sceneAction);
            vo.setReplyText(stringValue(result.get("replyText")));

            NpcResponseVO.NpcReply npcReply = new NpcResponseVO.NpcReply();
            npcReply.setNpcRoleId(dto.getNpcRoleId());
            npcReply.setRoleName(firstNonBlank(
                    stringValue(dto.getOutputConstraint() == null ? null : dto.getOutputConstraint().get("npcRoleName")),
                    stringValue(dto.getHardState() == null ? null : dto.getHardState().get("targetNpcRoleName")),
                    "AI NPC"
            ));
            npcReply.setReplyText(vo.getReplyText());
            vo.setNpcReplies(List.of(npcReply));

            List<Map<String, Object>> memoryCandidates = readMapList(result.get("memoryCandidates"));
            List<NpcResponseVO.MemoryWrite> memoryWrites = new ArrayList<>();
            for (Map<String, Object> item : memoryCandidates) {
                NpcResponseVO.MemoryWrite memoryWrite = new NpcResponseVO.MemoryWrite();
                memoryWrite.setMemoryType(stringValue(item.get("memoryType")));
                memoryWrite.setSummary(stringValue(item.get("summaryText")));
                memoryWrites.add(memoryWrite);
            }
            vo.setMemoryWrites(memoryWrites);
            return vo;
        } catch (Exception ignored) {
            return null;
        }
    }

    private Boolean requestMemoryUpsert(MemoryUpsertRequestDTO dto) {
        try {
            Map<String, Object> payload = Map.of(
                    "sessionId", stringValue(dto.getSessionId()),
                    "memoryType", stringValue(dto.getMemoryType()),
                    "sourceEventId", stringValue(dto.getSourceEventId()),
                    "summaryText", stringValue(dto.getSummaryText()),
                    "tags", dto.getTags() == null ? List.of() : dto.getTags(),
                    "importance", dto.getImportance() == null ? 0.5D : dto.getImportance()
            );
            Map<String, Object> result = postForMap("/internal/ai/memory/upsert", payload);
            return result == null ? null : Boolean.parseBoolean(String.valueOf(result.get("stored")));
        } catch (Exception ignored) {
            return null;
        }
    }

    private ConsistencyCheckVO requestConsistencyCheck(ConsistencyCheckRequestDTO dto) {
        try {
            Map<String, Object> payload = Map.of(
                    "sessionId", stringValue(dto.getSessionId()),
                    "candidateReply", stringValue(dto.getCandidateReply()),
                    "hardState", dto.getHardState() == null ? Map.of() : dto.getHardState(),
                    "visibleClues", dto.getVisibleClues() == null ? List.of() : dto.getVisibleClues(),
                    "branchState", dto.getBranchState() == null ? Map.of() : dto.getBranchState(),
                    "checkMode", stringValue(dto.getCheckMode())
            );
            Map<String, Object> result = postForMap("/internal/ai/consistency/check", payload);
            if (result == null) {
                return null;
            }

            ConsistencyCheckVO vo = new ConsistencyCheckVO();
            vo.setPassed(Boolean.parseBoolean(String.valueOf(result.get("passed"))));
            vo.setRiskFlag(stringValue(result.get("riskFlag")));
            vo.setIssues(readStringList(result.get("issues")));
            vo.setWarnings(readStringList(result.get("issues")));
            vo.setSuggestedFallbackReply(stringValue(result.get("suggestedFallbackReply")));
            return vo;
        } catch (Exception ignored) {
            return null;
        }
    }

    private Map<String, Object> postForMap(String path, Map<String, Object> payload)
            throws IOException, InterruptedException {
        String responseText = post(path, payload);
        if (responseText.isBlank()) {
            return null;
        }
        return OBJECT_MAPPER.readValue(responseText, new TypeReference<>() {
        });
    }

    private String post(String path, Map<String, Object> payload) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(normalizeBaseUrl(aiServiceBaseUrl) + path))
                .timeout(Duration.ofMillis(timeoutMillis))
                .header("Content-Type", "application/json")
                .header("X-Internal-Service-Token", internalServiceToken)
                .POST(HttpRequest.BodyPublishers.ofString(OBJECT_MAPPER.writeValueAsString(payload)))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            return "";
        }
        return response.body() == null ? "" : response.body();
    }

    private List<String> buildRiskNotes(Map<String, Object> result) {
        List<String> riskNotes = new ArrayList<>();
        List<String> issues = readStringList(result.get("riskNotes"));
        if (!issues.isEmpty()) {
            riskNotes.addAll(issues);
        }
        String riskFlag = stringValue(result.get("riskFlag"));
        if (!riskFlag.isBlank() && riskNotes.isEmpty() && !"LOW".equalsIgnoreCase(riskFlag)) {
            riskNotes.add("当前风险标记：" + riskFlag);
        }
        return riskNotes;
    }

    private String readOperationMode(CreatorAiAssistRequestDTO dto) {
        if (dto == null || dto.getContextPayload() == null) {
            return "";
        }
        return stringValue(dto.getContextPayload().get("operationMode"));
    }

    private List<String> readStringList(Object value) {
        if (!(value instanceof List<?> rawList)) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (Object item : rawList) {
            String text = stringValue(item);
            if (!text.isBlank()) {
                items.add(text);
            }
        }
        return items;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readMapList(Object value) {
        if (!(value instanceof List<?> rawList)) {
            return List.of();
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Object item : rawList) {
            if (item instanceof Map<?, ?> map) {
                items.add((Map<String, Object>) map);
            }
        }
        return items;
    }

    private String normalizeBaseUrl(String baseUrl) {
        String normalized = firstNonBlank(baseUrl, "http://127.0.0.1:8001");
        return normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
    }

    private Long firstNonBlankId(Long primary, Long fallback) {
        return primary != null ? primary : fallback;
    }

    private String resolveFallbackMemoryType(boolean npcScopeQuestion, boolean useClue, boolean progressRequest, boolean investigate) {
        if (npcScopeQuestion) {
            return "ROLE_MEMORY";
        }
        if (useClue) {
            return "CLUE_VERIFICATION";
        }
        if (progressRequest) {
            return "PROGRESS_HINT";
        }
        if (investigate) {
            return "INVESTIGATION_NOTE";
        }
        return "ROLE_MEMORY";
    }

    private String resolveFallbackMemorySummary(boolean npcScopeQuestion, boolean useClue, boolean progressRequest, boolean investigate, String input) {
        if (npcScopeQuestion) {
            return "玩家询问为何当前只有一个 NPC 回应，NPC 说明需拿线索当面追问旁人。";
        }
        if (useClue) {
            return "玩家已出示关键线索，需结合当前口供继续核验。";
        }
        if (progressRequest) {
            return "NPC 给出了非剧透推进建议，提示先核对时序与口供冲突。";
        }
        if (investigate) {
            return "玩家围绕当前线索发起调查，NPC 给出可追查的事实方向。";
        }
        return "NPC 记录了玩家当前发言：" + input;
    }

    private String resolveFallbackSceneActionType(boolean npcScopeQuestion, boolean useClue, boolean progressRequest, boolean investigate) {
        if (npcScopeQuestion) {
            return "EXPLAIN_NPC_SCOPE";
        }
        if (useClue) {
            return "REACT_TO_CLUE";
        }
        if (progressRequest) {
            return "GUIDE_PLAYER";
        }
        if (investigate) {
            return "ANSWER_INVESTIGATION";
        }
        return "HOLD_SCENE";
    }

    private String resolveFallbackSceneActionLabel(boolean npcScopeQuestion, boolean useClue, boolean progressRequest, boolean investigate) {
        if (npcScopeQuestion) {
            return "PLAYER_ASKED_OTHER_NPCS";
        }
        if (useClue) {
            return "PLAYER_PRESENTED_CLUE";
        }
        if (progressRequest) {
            return "NON_SPOILER_HINT";
        }
        if (investigate) {
            return "FACT_GUIDANCE";
        }
        return "WAIT_FOR_MORE_EVIDENCE";
    }

    private String resolveFallbackFocusClue(Map<String, Object> hardState) {
        List<Map<String, Object>> visibleClues = readMapList(hardState.get("visibleClues"));
        for (Map<String, Object> clue : visibleClues) {
            String title = firstNonBlank(
                    stringValue(clue.get("title")),
                    stringValue(clue.get("name")),
                    stringValue(clue.get("clueId"))
            );
            if (!title.isBlank()) {
                return title;
            }
        }
        return "";
    }

    private boolean containsInvestigationHint(String input) {
        return input.contains("木牌")
                || input.contains("血")
                || input.contains("更夫")
                || input.contains("账房")
                || input.toLowerCase(Locale.ROOT).contains("inspect");
    }

    private boolean containsProgressHint(String input) {
        return input.contains("下一步")
                || input.contains("怎么推进")
                || input.contains("如何推进")
                || input.contains("没方向")
                || input.contains("没有方向")
                || input.contains("先查什么")
                || input.contains("怎么办");
    }

    private boolean containsNpcScopeQuestion(String input) {
        return input.contains("其他人")
                || input.contains("旁人")
                || input.contains("别人")
                || input.contains("只有你")
                || input.contains("你一个人")
                || input.contains("谁来回复")
                || input.contains("谁会回应")
                || input.contains("没人回复");
    }

    private boolean containsVoiceCheck(String input) {
        return input.contains("有声音")
                || input.contains("听得见")
                || input.contains("听得到")
                || input.contains("听见")
                || input.contains("听到")
                || input.contains("我说的话");
    }

    private boolean containsPushback(String input) {
        return input.contains("教我做事")
                || input.contains("凭什么")
                || input.contains("什么意思")
                || input.contains("少教");
    }

    private boolean containsHiddenClue(String candidateReply, Object hiddenClueNames) {
        if (!(hiddenClueNames instanceof List<?> hiddenNames) || candidateReply.isBlank()) {
            return false;
        }
        for (Object hiddenName : hiddenNames) {
            String token = stringValue(hiddenName);
            if (!token.isBlank() && candidateReply.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private List<String> buildRewriteSuggestions(String sourceText, String instruction) {
        String seedText = firstNonBlank(sourceText, instruction);
        boolean hasNightBanquet = seedText.contains("夜宴");
        boolean hasLedger = seedText.contains("账册");
        boolean hasAncestralHall = seedText.contains("祠堂");

        return List.of(
                hasNightBanquet
                        ? "第一幕：夜宴开场，众人带着各自秘密入席。"
                        : "第一幕：风雪夜色里，众人奉诏入局，表面守礼，暗中各怀筹谋。",
                hasLedger
                        ? "第二幕：侍从失踪，账册残页引出旧案。"
                        : "第二幕：侍从临阵失踪，一枚残缺信物逼出旧日恩怨。",
                hasAncestralHall || instruction.contains("礼制")
                        ? "第三幕：众人在祠堂对质，必须做出阵营选择。"
                        : "第三幕：众人在灯影下摊开真相，被迫在礼法与私欲之间抉择。"
        );
    }

    private List<String> buildBranchSuggestions(String sourceText, String instruction) {
        String seedText = firstNonBlank(sourceText, instruction, "夜宴");
        String leadingToken = extractLeadingToken(seedText);

        return List.of(
                String.format("支线一：%s之后，回廊密谈逼出账册残页的真正去向。", leadingToken),
                String.format("支线二：%s的余波蔓延至祠堂偏殿，旧案证词开始相互冲撞。", leadingToken),
                String.format("支线三：当%s成为公开证据，阵营之间将提前进入试探与站队。", leadingToken)
        );
    }

    private String extractLeadingToken(String seedText) {
        if (seedText.contains("夜宴")) {
            return "夜宴";
        }
        if (seedText.contains("祠堂")) {
            return "祠堂";
        }
        if (seedText.contains("账册")) {
            return "账册残页";
        }
        return "当前局势";
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }
}
