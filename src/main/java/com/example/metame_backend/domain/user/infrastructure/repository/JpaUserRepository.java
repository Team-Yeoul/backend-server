package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * JPA 기반 사용자 저장소.
 * <p>
 * JpaRepository를 상속하면서 UserRepositoryPort도 구현하여
 * 헥사고날 아키텍처의 아웃바운드 어댑터 역할을 수행한다.
 */
public interface JpaUserRepository extends JpaRepository<UserEntity, UUID>, UserRepositoryPort {

    @Override
    Optional<UserEntity> findByEmail(String email);

    @Override
    boolean existsByEmail(String email);
}
