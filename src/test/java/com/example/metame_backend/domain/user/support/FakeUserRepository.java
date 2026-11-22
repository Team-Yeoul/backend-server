package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.User;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserRepository implements UserRepositoryPort {

    private final Map<UUID, User> store = new LinkedHashMap<>();

    @Override
    public Optional<User> findById(UUID userId) {
        return Optional.ofNullable(store.get(userId)).filter(u -> !u.isDeleted());
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return store.values().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    @Override
    public Optional<User> findByIdForUpdate(UUID userId) {
        return findById(userId);
    }

    @Override
    public Optional<User> findByEmailForUpdate(String email) {
        return findByEmail(email);
    }

    @Override
    public Optional<User> findByGoogleSub(String googleSub) {
        return store.values().stream()
                .filter(u -> !u.isDeleted() && googleSub.equals(u.getGoogleSub()))
                .findFirst();
    }

    @Override
    public boolean existsById(UUID userId) {
        return findById(userId).isPresent();
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public User save(User user) {
        UUID id = user.getUserId() != null ? user.getUserId() : UUID.randomUUID();
        User saved = User.builder()
                .userId(id)
                .username(user.getUsername())
                .email(user.getEmail())
                .passwordHash(user.getPasswordHash())
                .googleSub(user.getGoogleSub())
                .role(user.getRole())
                .birthDate(user.getBirthDate())
                .deletedAt(user.getDeletedAt())
                .fastDeleteRequested(user.isFastDeleteRequested())
                .guardianConsentAt(user.getGuardianConsentAt())
                .createdAt(user.getCreatedAt())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public List<User> findAllDueForPurge(LocalDateTime referenceTime) {
        return store.values().stream()
                .filter(u -> u.isPurgeDue(referenceTime))
                .toList();
    }

    @Override
    public void purge(UUID userId) {
        store.remove(userId);
    }
}
