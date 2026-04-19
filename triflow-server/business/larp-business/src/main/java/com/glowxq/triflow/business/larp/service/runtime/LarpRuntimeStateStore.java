package com.glowxq.triflow.business.larp.service.runtime;

import com.glowxq.triflow.business.larp.pojo.vo.PlayerActiveSessionVO;

import java.util.Optional;

public interface LarpRuntimeStateStore {

    void saveSessionSnapshot(LarpSessionRuntimeSnapshot snapshot);

    Optional<LarpSessionRuntimeSnapshot> findSessionSnapshot(Long sessionId);

    Optional<LarpSessionRuntimeSnapshot> findSessionSnapshotByRoomId(Long roomId);

    void saveActiveSession(Long userId, PlayerActiveSessionVO session);

    Optional<PlayerActiveSessionVO> findActiveSession(Long userId);

    void clearActiveSession(Long userId);

    static LarpRuntimeStateStore noop() {
        return NoopHolder.INSTANCE;
    }

    final class NoopHolder {
        private static final LarpRuntimeStateStore INSTANCE = new LarpRuntimeStateStore() {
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
        };

        private NoopHolder() {
        }
    }
}
