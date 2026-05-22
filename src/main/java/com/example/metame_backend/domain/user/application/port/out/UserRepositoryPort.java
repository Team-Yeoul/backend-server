package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;

import java.util.Optional;
import java.util.UUID;

/**
 * 사용자 저장소 아웃바운드 포트.
 * <p>
 * Application 레이어가 인프라스트럭처(JPA)에 직접 의존하지 않도록 추상화한다.
 * DIP 원칙 준수 — 구현체 교체 시 Service 코드 수정 불필요.
 */
public interface UserRepositoryPort {

    Optional<UserEntity> findById(UUID userId);

    Optional<UserEntity> findByEmail(String email);

    boolean existsById(UUID userId);

    boolean existsByEmail(String email);

    UserEntity save(UserEntity user);

    void delete(UserEntity user);
}
