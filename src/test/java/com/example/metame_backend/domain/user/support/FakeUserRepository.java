package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.User;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserRepository implements UserRepositoryPort {

    private final Map<UUID, User> store = new LinkedHashMap<>();

    @Override
    public Optional<User> findById(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return store.values().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    @Override
    public boolean existsById(UUID userId) {
        return store.containsKey(userId);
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
                .role(user.getRole())
                .birthDate(user.getBirthDate())
                .deletedAt(user.getDeletedAt())
                .guardianConsentAt(user.getGuardianConsentAt())
                .createdAt(user.getCreatedAt())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public void delete(User user) {
        store.remove(user.getUserId());
    }
}
