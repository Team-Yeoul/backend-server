package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserRepository implements UserRepositoryPort {

    private final Map<UUID, UserEntity> store = new LinkedHashMap<>();

    @Override
    public Optional<UserEntity> findById(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public Optional<UserEntity> findByEmail(String email) {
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
    public UserEntity save(UserEntity user) {
        if (user.getUserId() == null) {
            ReflectionTestUtils.setField(user, "userId", UUID.randomUUID());
        }
        store.put(user.getUserId(), user);
        return user;
    }

    @Override
    public void delete(UserEntity user) {
        store.remove(user.getUserId());
    }
}
