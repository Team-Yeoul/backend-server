package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.UserProfile;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepositoryPort {

    Optional<UserProfile> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    UserProfile save(UserProfile profile);

    void deleteByUserId(UUID userId);
}
