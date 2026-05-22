package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * 별명 저장소 아웃바운드 포트.
 */
public interface NicknameRepositoryPort {

    Page<NicknameEntity> findByUserId(UUID userId, Pageable pageable);

    Page<NicknameEntity> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable);

    NicknameEntity save(NicknameEntity nickname);

    void deleteByUserId(UUID userId);
}
