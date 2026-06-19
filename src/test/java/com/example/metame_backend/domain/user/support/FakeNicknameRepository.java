package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FakeNicknameRepository implements NicknameRepositoryPort {

    private final Map<UUID, NicknameEntity> store = new LinkedHashMap<>();

    @Override
    public Page<NicknameEntity> findByUserId(UUID userId, Pageable pageable) {
        List<NicknameEntity> content = store.values().stream()
                .filter(n -> userId.equals(n.getUserId()))
                .toList();
        return new PageImpl<>(content, pageable, content.size());
    }

    @Override
    public Page<NicknameEntity> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable) {
        List<NicknameEntity> content = store.values().stream()
                .filter(n -> userId.equals(n.getUserId()) && type == n.getNicknameType())
                .toList();
        return new PageImpl<>(content, pageable, content.size());
    }

    @Override
    public NicknameEntity save(NicknameEntity nickname) {
        if (nickname.getNicknameId() == null) {
            ReflectionTestUtils.setField(nickname, "nicknameId", UUID.randomUUID());
        }
        store.put(nickname.getNicknameId(), nickname);
        return nickname;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.values().removeIf(n -> userId.equals(n.getUserId()));
    }
}
