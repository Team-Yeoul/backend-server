package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface NicknameRepositoryPort {

    Page<NicknameEntity> findByUserId(UUID userId, Pageable pageable);

    Page<NicknameEntity> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable);

    Optional<NicknameEntity> findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(UUID userId, NicknameType type);

    NicknameEntity save(NicknameEntity nickname);

    void deleteByUserId(UUID userId);
}
