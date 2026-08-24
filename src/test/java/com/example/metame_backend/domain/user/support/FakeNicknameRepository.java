package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FakeNicknameRepository implements NicknameRepositoryPort {

    private final Map<UUID, Nickname> store = new LinkedHashMap<>();

    @Override
    public Page<Nickname> findByUserId(UUID userId, Pageable pageable) {
        List<Nickname> content = store.values().stream()
                .filter(n -> userId.equals(n.getUserId()))
                .toList();
        return new PageImpl<>(content, pageable, content.size());
    }

    @Override
    public Page<Nickname> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable) {
        List<Nickname> content = store.values().stream()
                .filter(n -> userId.equals(n.getUserId()) && type == n.getNicknameType())
                .toList();
        return new PageImpl<>(content, pageable, content.size());
    }

    @Override
    public Nickname save(Nickname nickname) {
        UUID id = nickname.getNicknameId() != null ? nickname.getNicknameId() : UUID.randomUUID();
        Nickname saved = Nickname.builder()
                .nicknameId(id)
                .userId(nickname.getUserId())
                .nicknameType(nickname.getNicknameType())
                .monsterId(nickname.getMonsterId())
                .reason(nickname.getReason())
                .createdBy(nickname.getCreatedBy())
                .createdAt(nickname.getCreatedAt())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.values().removeIf(n -> userId.equals(n.getUserId()));
    }
}
