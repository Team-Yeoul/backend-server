package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.domain.UserProfile;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class UserProfileRepositoryAdapter implements UserProfileRepositoryPort {

    private final JpaUserProfileRepository jpaUserProfileRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<UserProfile> findByUserId(UUID userId) {
        return jpaUserProfileRepository.findByUserId(userId).map(UserProfileEntity::toDomain);
    }

    @Override
    public Optional<UserProfile> findByUserIdForUpdate(UUID userId) {
        return jpaUserProfileRepository.findByUserId(userId).map(entity -> {
            // 이미 영속성 컨텍스트에 있는 엔티티도 DB에서 다시 읽고 잠근다
            entityManager.refresh(entity, LockModeType.PESSIMISTIC_WRITE);
            return entity.toDomain();
        });
    }

    @Override
    public boolean existsByUserId(UUID userId) {
        return jpaUserProfileRepository.existsByUserId(userId);
    }

    @Override
    public UserProfile save(UserProfile profile) {
        return jpaUserProfileRepository.save(UserProfileEntity.fromDomain(profile)).toDomain();
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jpaUserProfileRepository.deleteByUserId(userId);
    }
}
