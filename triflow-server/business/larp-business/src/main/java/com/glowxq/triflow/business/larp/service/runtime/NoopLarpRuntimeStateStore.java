package com.glowxq.triflow.business.larp.service.runtime;

import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnMissingBean(LarpRuntimeStateStore.class)
public class NoopLarpRuntimeStateStore implements LarpRuntimeStateStore {

    @Override
    public void saveSessionSnapshot(LarpSessionRuntimeSnapshot snapshot) {
    }

    @Override
    public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshot(Long sessionId) {
        return Optional.empty();
    }

    @Override
    public Optional<LarpSessionRuntimeSnapshot> findSessionSnapshotByRoomId(Long roomId) {
        return Optional.empty();
    }

    @Override
    public void saveActiveSession(Long userId, PlayerActiveSessionVO session) {
    }

    @Override
    public Optional<PlayerActiveSessionVO> findActiveSession(Long userId) {
        return Optional.empty();
    }

    @Override
    public void clearActiveSession(Long userId) {
    }
}
