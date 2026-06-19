package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserProfileRepository implements UserProfileRepositoryPort {

    private final Map<UUID, UserProfileEntity> store = new LinkedHashMap<>();

    @Override
    public Optional<UserProfileEntity> findByUserId(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public boolean existsByUserId(UUID userId) {
        return store.containsKey(userId);
    }

    @Override
    public UserProfileEntity save(UserProfileEntity profile) {
        if (profile.getProfileId() == null) {
            ReflectionTestUtils.setField(profile, "profileId", UUID.randomUUID());
        }
        store.put(profile.getUserId(), profile);
        return profile;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.remove(userId);
    }
}
