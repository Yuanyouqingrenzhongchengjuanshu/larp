package com.glowxq.triflow.business.larp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.service.impl.LarpInternalAiServiceImpl;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LarpInternalAiServiceImplTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Test
    void shouldSendSceneAndContextPayloadToAiService() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>("");
        AtomicReference<String> capturedToken = new AtomicReference<>("");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/ai/creator-assist", exchange -> {
            capturedToken.set(exchange.getRequestHeaders().getFirst("X-Internal-Service-Token"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = """
                    {
                      "suggestions": ["节点建议：夜宴开席，众人互试虚实。"],
                      "riskNotes": ["当前按 append 模式生成，不会直接覆盖既有剧情。"],
                      "structuredPayload": {
                        "title": "长夜宫谋",
                        "theme": "宫廷权谋"
                      },
                      "operationMode": "append",
                      "riskFlag": "LOW"
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(body);
            }
        });
        server.start();

        try {
            LarpInternalAiServiceImpl service = new LarpInternalAiServiceImpl();
            setField(service, "aiServiceBaseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
            setField(service, "internalServiceToken", "test-internal-token");
            setField(service, "timeoutMillis", 5000L);

            CreatorAiAssistRequestDTO dto = new CreatorAiAssistRequestDTO();
            dto.setScriptId(1001L);
            dto.setScriptVersionId(2001L);
            dto.setAssistType("REWRITE_SETTING");
            dto.setScene("PLOT_EDITOR");
            dto.setContextPayload(Map.of(
                    "operationMode", "append",
                    "nodes", List.of(
                            Map.of(
                                    "nodeId", "node-1",
                                    "nodeType", "OPENING",
                                    "stageOrder", 1,
                                    "summary", "夜宴开席，众人互试虚实。"
                            )
                    ),
                    "branches", List.of()
            ));
            dto.setWorldType("架空古风");
            dto.setInstruction("请补一组剧情候选");

            AiAssistTaskVO result = service.creatorAssist(dto);

            assertNotNull(result);
            assertFalse(result.getSuggestions().isEmpty());
            assertEquals("test-internal-token", capturedToken.get());
            assertEquals("append", result.getOperationMode());
            assertNotNull(result.getStructuredPayload());
            assertEquals("长夜宫谋", String.valueOf(result.getStructuredPayload().get("title")));

            JsonNode payload = OBJECT_MAPPER.readTree(capturedBody.get());
            assertEquals("PLOT_EDITOR", payload.get("scene").asText());
            assertEquals("append", payload.get("contextPayload").get("operationMode").asText());
            assertTrue(payload.get("contextPayload").get("nodes").isArray());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldForwardSelectedModelConfigToAiService() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>("");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/ai/creator-assist", exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = """
                    {
                      "suggestions": ["节点建议：使用用户自定义模型生成。"],
                      "riskNotes": [],
                      "operationMode": "append",
                      "riskFlag": "LOW",
                      "confidenceLevel": "HIGH"
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(body);
            }
        });
        server.start();

        try {
            LarpInternalAiServiceImpl service = new LarpInternalAiServiceImpl();
            setField(service, "aiServiceBaseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
            setField(service, "internalServiceToken", "test-internal-token");
            setField(service, "timeoutMillis", 5000L);

            CreatorAiAssistRequestDTO dto = new CreatorAiAssistRequestDTO();
            dto.setAssistType("REWRITE_SETTING");
            dto.setScene("PLOT_EDITOR");
            dto.setWorldType("架空古风");
            dto.setInstruction("请使用用户选择的模型生成剧情候选");
            dto.setModelConfig(Map.of(
                    "provider", "custom-openai",
                    "baseUrl", "https://example.test/v1",
                    "apiKey", "user-secret-key",
                    "modelName", "moonshot-v1-8k",
                    "temperature", 0.4D,
                    "timeoutSeconds", 45
            ));

            AiAssistTaskVO result = service.creatorAssist(dto);

            assertNotNull(result);
            JsonNode payload = OBJECT_MAPPER.readTree(capturedBody.get());
            assertEquals("custom-openai", payload.get("modelConfig").get("provider").asText());
            assertEquals("https://example.test/v1", payload.get("modelConfig").get("baseUrl").asText());
            assertEquals("user-secret-key", payload.get("modelConfig").get("apiKey").asText());
            assertEquals("moonshot-v1-8k", payload.get("modelConfig").get("modelName").asText());
            assertEquals(0.4D, payload.get("modelConfig").get("temperature").asDouble(), 0.001D);
            assertEquals(45, payload.get("modelConfig").get("timeoutSeconds").asInt());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldExposeRiskLevelSeparatelyWhenNpcRespondReturnsRiskFlag() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/ai/npc/respond", exchange -> {
            byte[] body = """
                    {
                      "requestId": "ai_req_9001",
                      "replyText": "“先把夜巡木牌和更房口供冲突并在一起看，话别急着说死。”",
                      "sceneAction": {
                        "actionType": "GUIDE_PLAYER",
                        "reason": "NON_SPOILER_HINT"
                      },
                      "memoryCandidates": [
                        {
                          "summaryText": "玩家需要先核对夜巡木牌与更房口供冲突。",
                          "memoryType": "PROGRESS_HINT",
                          "importance": 0.8,
                          "tags": ["npc", "guide"]
                        }
                      ],
                      "riskFlag": "MEDIUM",
                      "confidenceLevel": "HIGH",
                      "evidenceRefs": []
                    }
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(body);
            }
        });
        server.start();

        try {
            LarpInternalAiServiceImpl service = new LarpInternalAiServiceImpl();
            setField(service, "aiServiceBaseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
            setField(service, "internalServiceToken", "test-internal-token");
            setField(service, "timeoutMillis", 5000L);

            NpcRespondRequestDTO dto = new NpcRespondRequestDTO();
            dto.setSessionId(8001L);
            dto.setRoomId(7001L);
            dto.setScriptId(13L);
            dto.setScriptVersionId(101L);
            dto.setNpcRoleId(3001L);
            dto.setPlayerAction(Map.of("actionType", "SPEAK", "content", "下一步该查什么"));
            dto.setHardState(Map.of("currentStageId", "stage-opening"));
            dto.setOutputConstraint(Map.of(
                    "npcRoleName", "更夫",
                    "includeNextStepInReply", Boolean.TRUE
            ));

            NpcResponseVO result = service.npcRespond(dto);

            assertNotNull(result);
            assertEquals("GUIDE_PLAYER", result.getSceneAction().getActionType());
            assertEquals("NON_SPOILER_HINT", result.getSceneAction().getActionLabel());
            assertFalse(result.getReplyText().contains("下一步"));
            assertFalse(result.getNpcReplies().getFirst().getReplyText().contains("下一步"));
            assertEquals("PROGRESS_HINT", result.getMemoryWrites().getFirst().getMemoryType());
            assertNull(result.getRiskNotice());
            Field riskLevelField = NpcResponseVO.class.getDeclaredField("riskLevel");
            riskLevelField.setAccessible(true);
            assertEquals("MEDIUM", riskLevelField.get(result));
            Method getRiskLevel = NpcResponseVO.class.getMethod("getRiskLevel");
            assertEquals("MEDIUM", getRiskLevel.invoke(result));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldFallbackNaturallyForNpcScopeQuestionWhenAiServiceUnavailable() throws Exception {
        LarpInternalAiServiceImpl service = new LarpInternalAiServiceImpl();
        setField(service, "aiServiceBaseUrl", "http://127.0.0.1:1");
        setField(service, "internalServiceToken", "test-internal-token");
        setField(service, "timeoutMillis", 200L);

        NpcRespondRequestDTO dto = new NpcRespondRequestDTO();
        dto.setSessionId(8002L);
        dto.setRoomId(7002L);
        dto.setScriptId(13L);
        dto.setScriptVersionId(101L);
        dto.setNpcRoleId(3001L);
        dto.setPlayerAction(Map.of("actionType", "SPEAK", "content", "为什么只有你一个人回复？其他人呢？"));
        dto.setHardState(Map.of(
                "currentStageId", "stage-opening",
                "currentStageName", "开场导入",
                "targetNpcRoleName", "更夫",
                "visibleClues", List.of(Map.of("title", "夜巡木牌"))
        ));
        dto.setOutputConstraint(Map.of("npcRoleName", "更夫"));

        NpcResponseVO result = service.npcRespond(dto);

        assertNotNull(result);
        assertFalse(result.getReplyText().contains("今夜风紧"));
        assertFalse(result.getReplyText().contains("下一步"));
        assertTrue(result.getReplyText().contains("旁人") || result.getReplyText().contains("其他"));
        assertEquals("EXPLAIN_NPC_SCOPE", result.getSceneAction().getActionType());
        assertEquals("PLAYER_ASKED_OTHER_NPCS", result.getSceneAction().getActionLabel());
    }

    @Test
    void shouldFallbackForCreatorAssistWhenAiServiceUnavailable() throws Exception {
        LarpInternalAiServiceImpl service = new LarpInternalAiServiceImpl();
        setField(service, "aiServiceBaseUrl", "http://127.0.0.1:1");
        setField(service, "internalServiceToken", "test-internal-token");
        setField(service, "timeoutMillis", 200L);

        CreatorAiAssistRequestDTO dto = new CreatorAiAssistRequestDTO();
        dto.setAssistType("REWRITE_SETTING");
        dto.setWorldType("架空古风");
        dto.setSourceText("宫廷疑案");
        dto.setInstruction("请生成三幕式国风剧情草稿");

        AiAssistTaskVO result = service.creatorAssist(dto);

        assertNotNull(result);
        assertFalse(result.getSuggestions().isEmpty());
        assertEquals("SUCCESS", result.getStatus());
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = LarpInternalAiServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
