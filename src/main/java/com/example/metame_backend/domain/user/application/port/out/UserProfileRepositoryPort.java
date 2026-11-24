package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.UserProfile;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepositoryPort {

    Optional<UserProfile> findByUserId(UUID userId);

    /** 같은 사용자의 프로필 변경을 직렬화하기 위해 행 잠금(PESSIMISTIC_WRITE)을 걸고 DB에서 다시 읽는다. 트랜잭션 안에서만 호출한다. */
    Optional<UserProfile> findByUserIdForUpdate(UUID userId);

    boolean existsByUserId(UUID userId);

    UserProfile save(UserProfile profile);

    void deleteByUserId(UUID userId);
}
