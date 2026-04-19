package com.glowxq.triflow.business.larp.service.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnBean(RedisTemplate.class)
public class RedisLarpRuntimeStateStore implements LarpRuntimeStateStore {

    private static final String SESSION_KEY_PREFIX = "larp:runtime:session:";
    private static final String ROOM_INDEX_KEY_PREFIX = "larp:runtime:room:";
    private static final String ACTIVE_SESSION_KEY_PREFIX = "larp:runtime:active-user:";

    private final RedisTemplate<Object, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${triflow.larp.runtime.ttl-seconds:86400}")
    private long ttlSeconds;

    @Override
    public void saveSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
        if (snapshot == null || snapshot.getSessionId() == null || snapshot.getRoomId() == null) {
            return;
        }
        writeJson(sessionKey(snapshot.getSessionId()), snapshot);
        writeString(roomIndexKey(snapshot.getRoomId()), String.valueOf(snapshot.getSessionId()));
    }

    @Override
    public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshot(Long sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        return readJson(sessionKey(sessionId), LarpSessionRuntimeSnapshot.class);
    }

    @Override
    public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshotByRoomId(Long roomId) {
        if (roomId == null) {
            return Optional.empty();
        }
        Object sessionIdValue = readValue(roomIndexKey(roomId));
        if (sessionIdValue == null) {
            return Optional.empty();
        }
        String sessionId = String.valueOf(sessionIdValue);
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        try {
            return findSessionSnapshot(Long.valueOf(sessionId));
        } catch (NumberFormatException exception) {
            log.warn("读取剧本房间索引失败, roomId={}, sessionId={}", roomId, sessionId, exception);
            return Optional.empty();
        }
    }

    @Override
    public void saveActiveSession(Long userId, PlayerActiveSessionVO session) {
        if (userId == null || session == null || session.getSessionId() == null) {
            return;
        }
        writeJson(activeSessionKey(userId), session);
    }

    @Override
    public Optional<PlayerActiveSessionVO> findActiveSession(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return readJson(activeSessionKey(userId), PlayerActiveSessionVO.class);
    }

    @Override
    public void clearActiveSession(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            redisTemplate.delete(activeSessionKey(userId));
        } catch (Exception exception) {
            log.warn("清理剧本玩家活跃会话失败, userId={}", userId, exception);
        }
    }

    private void writeJson(String key, Object value) {
        writeValue(key, value);
    }

    private <T> Optional<T> readJson(String key, Class<T> clazz) {
        Object rawValue = readValue(key);
        if (rawValue == null) {
            return Optional.empty();
        }
        try {
            if (clazz.isInstance(rawValue)) {
                return Optional.of(clazz.cast(rawValue));
            }
            if (rawValue instanceof String json) {
                if (json.isBlank()) {
                    return Optional.empty();
                }
                return Optional.of(objectMapper.readValue(json, clazz));
            }
            return Optional.of(objectMapper.convertValue(rawValue, clazz));
        } catch (Exception exception) {
            log.warn("读取剧本运行时快照失败, key={}", key, exception);
            return Optional.empty();
        }
    }

    private void writeString(String key, String value) {
        writeValue(key, value);
    }

    private void writeValue(String key, Object value) {
        Duration ttl = ttlSeconds <= 0 ? Duration.ZERO : Duration.ofSeconds(ttlSeconds);
        try {
            if (ttl.isZero() || ttl.isNegative()) {
                redisTemplate.opsForValue().set(key, value);
                return;
            }
            redisTemplate.opsForValue().set(key, value, ttl);
        } catch (Exception exception) {
            log.warn("写入剧本运行态缓存失败, key={}", key, exception);
        }
    }

    private Object readValue(String key) {
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception exception) {
            log.warn("读取剧本运行态缓存失败, key={}", key, exception);
            return null;
        }
    }

    private String sessionKey(Long sessionId) {
        return SESSION_KEY_PREFIX + sessionId;
    }

    private String roomIndexKey(Long roomId) {
        return ROOM_INDEX_KEY_PREFIX + roomId;
    }

    private String activeSessionKey(Long userId) {
        return ACTIVE_SESSION_KEY_PREFIX + userId;
    }
}
