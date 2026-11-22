package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.User;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepositoryPort {

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    /** 사용자 행을 잠그고 최신 상태로 읽는다. 비밀번호 로그인과 재설정이 같은 행으로 직렬화되도록 한다. 트랜잭션 안에서 호출한다. */
    Optional<User> findByEmailForUpdate(String email);

    /** 사용자 행을 ID로 잠그고 읽는다. 동의 상태 변경과 파기 실행을 같은 사용자 단위로 직렬화할 때 쓴다. 트랜잭션 안에서 호출한다. */
    Optional<User> findByIdForUpdate(UUID userId);

    Optional<User> findByGoogleSub(String googleSub);

    boolean existsById(UUID userId);

    boolean existsByEmail(String email);

    User save(User user);

    List<User> findAllDueForPurge(LocalDateTime referenceTime);

    void purge(UUID userId);
}
