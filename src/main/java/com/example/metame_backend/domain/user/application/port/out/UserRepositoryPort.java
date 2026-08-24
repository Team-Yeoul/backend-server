package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.User;

import java.util.Optional;
import java.util.UUID;

public interface UserRepositoryPort {

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    boolean existsById(UUID userId);

    boolean existsByEmail(String email);

    User save(User user);

    void delete(User user);
}
