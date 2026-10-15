package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepositoryPort {

    private final JpaUserRepository jpaUserRepository;

    @Override
    public Optional<User> findById(UUID userId) {
        return jpaUserRepository.findByUserIdAndDeletedAtIsNull(userId).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return jpaUserRepository.findByEmail(email).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByGoogleSub(String googleSub) {
        return jpaUserRepository.findByGoogleSubAndDeletedAtIsNull(googleSub).map(UserEntity::toDomain);
    }

    @Override
    public boolean existsById(UUID userId) {
        return jpaUserRepository.existsByUserIdAndDeletedAtIsNull(userId);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpaUserRepository.existsByEmail(email);
    }

    @Override
    public User save(User user) {
        return jpaUserRepository.save(UserEntity.fromDomain(user)).toDomain();
    }

    @Override
    public List<User> findAllDueForPurge(LocalDateTime referenceTime) {
        return jpaUserRepository.findAllByDeletedAtIsNotNull().stream()
                .map(UserEntity::toDomain)
                .filter(user -> user.isPurgeDue(referenceTime))
                .toList();
    }

    @Override
    public void purge(UUID userId) {
        jpaUserRepository.deleteById(userId);
    }
}
