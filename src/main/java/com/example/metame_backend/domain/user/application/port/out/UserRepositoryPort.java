package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.User;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepositoryPort {

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    Optional<User> findByGoogleSub(String googleSub);

    boolean existsById(UUID userId);

    boolean existsByEmail(String email);

    User save(User user);

    List<User> findAllDueForPurge(LocalDateTime referenceTime);

    void purge(UUID userId);
}
