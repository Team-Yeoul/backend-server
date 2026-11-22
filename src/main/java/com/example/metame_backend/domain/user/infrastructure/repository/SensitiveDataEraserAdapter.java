package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.SensitiveDataErasurePort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 민감정보 파기 쿼리. 자식 행을 먼저 지운다.
 * FK가 없는 테이블은 여기서 직접 지우고, FK가 있는 테이블은 부모 삭제의 ON DELETE CASCADE에 기대지 않고 명시적으로 지운다.
 * 주의: 이 목록을 바꾸면 계정 파기(UserRepositoryAdapter)의 목록과 함께 맞춘다.
 */
@Repository
public class SensitiveDataEraserAdapter implements SensitiveDataErasurePort {

    private static final List<String> ERASE_SQL = List.of(
            "DELETE FROM mirror_monster_detections WHERE mirror_id IN "
                    + "(SELECT mirror_id FROM objective_mirrors WHERE user_id = :userId)",
            "DELETE FROM objective_mirrors WHERE user_id = :userId",
            "DELETE FROM user_monsters WHERE user_id = :userId",
            "DELETE FROM outbox_events WHERE aggregate_id IN (SELECT m.message_id FROM ai_chat_messages m "
                    + "JOIN ai_chat_sessions s ON s.session_id = m.session_id WHERE s.user_id = :userId)",
            "DELETE FROM branch_relations WHERE session_id IN "
                    + "(SELECT session_id FROM ai_chat_sessions WHERE user_id = :userId)",
            "DELETE FROM ai_chat_sessions WHERE user_id = :userId",
            "DELETE FROM user_topics WHERE user_id = :userId",
            "DELETE FROM user_insights WHERE user_id = :userId",
            "DELETE FROM metacognition_tags WHERE user_id = :userId",
            "DELETE FROM metacog_bettings WHERE user_id = :userId",
            "DELETE FROM metacog_triggers WHERE user_id = :userId",
            "DELETE FROM daily_records WHERE user_id = :userId",
            "DELETE FROM diary_drafts WHERE user_id = :userId",
            "DELETE FROM reports WHERE user_id = :userId",
            "DELETE FROM mood_records WHERE user_id = :userId"
    );

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public void eraseSensitiveData(UUID userId) {
        for (String sql : ERASE_SQL) {
            entityManager.createNativeQuery(sql)
                    .setParameter("userId", userId)
                    .executeUpdate();
        }
    }
}
