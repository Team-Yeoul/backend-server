package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepositoryPort {

    // users(user_id)에 FK가 없어 DB의 ON DELETE CASCADE가 닿지 않는 사용자 소유 테이블을 먼저 지운다.
    // 순서가 중요하다: 자식(미러 탐지, 메시지 이벤트)을 부모(미러, 세션) 삭제보다 앞에 둔다.
    // 상담 세션을 지우면 브랜치/메시지/배치 등은 session FK의 ON DELETE CASCADE로 함께 지워진다.
    // 위기 감지 로그와 구독은 여기서 지우지 않는다 (V37: 익명화 보존, users 삭제 시 user_id가 NULL이 됨).
    private static final List<String> FK_LESS_OWNED_DATA_PURGE_SQL = List.of(
            "DELETE FROM mirror_monster_detections WHERE mirror_id IN "
                    + "(SELECT mirror_id FROM objective_mirrors WHERE user_id = :userId)",
            "DELETE FROM objective_mirrors WHERE user_id = :userId",
            "DELETE FROM user_monsters WHERE user_id = :userId",
            "DELETE FROM device_tokens WHERE user_id = :userId",
            "DELETE FROM outbox_events WHERE aggregate_id IN (SELECT m.message_id FROM ai_chat_messages m "
                    + "JOIN ai_chat_sessions s ON s.session_id = m.session_id WHERE s.user_id = :userId)",
            "DELETE FROM branch_relations WHERE session_id IN "
                    + "(SELECT session_id FROM ai_chat_sessions WHERE user_id = :userId)",
            "DELETE FROM ai_chat_sessions WHERE user_id = :userId",
            "DELETE FROM user_topics WHERE user_id = :userId",
            "DELETE FROM user_insights WHERE user_id = :userId"
    );

    private final JpaUserRepository jpaUserRepository;
    private final EntityManager entityManager;

    @Override
    public Optional<User> findById(UUID userId) {
        return jpaUserRepository.findByUserIdAndDeletedAtIsNull(userId).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return jpaUserRepository.findByEmail(email).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByIdForUpdate(UUID userId) {
        return jpaUserRepository.findByIdForUpdate(userId).map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmailForUpdate(String email) {
        return jpaUserRepository.findByEmailForUpdate(email).map(UserEntity::toDomain);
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

    /**
     * 사용자 소유 데이터를 모두 지운 뒤 users 행을 삭제한다. 호출한 트랜잭션 안에서 실행된다.
     * 신원 식별자가 남는 위기 감지 로그와 구독은 users 삭제 시 DB가 user_id를 NULL로 바꾼다.
     */
    @Override
    public void purge(UUID userId) {
        for (String sql : FK_LESS_OWNED_DATA_PURGE_SQL) {
            entityManager.createNativeQuery(sql)
                    .setParameter("userId", userId)
                    .executeUpdate();
        }
        jpaUserRepository.deleteById(userId);
    }
}
