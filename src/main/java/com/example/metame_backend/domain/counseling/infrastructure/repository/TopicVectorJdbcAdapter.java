package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.TopicVectorStorePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** pgvector 주제 임베딩 쓰기와 근접 검색. JPA가 vector 타입을 다루지 못하므로 SQL로 쓴다. */
@Repository
@RequiredArgsConstructor
public class TopicVectorJdbcAdapter implements TopicVectorStorePort {

    private static final String NEAREST_SQL =
            "SELECT topic_id, 1 - (embedding <=> CAST(:vector AS vector)) AS similarity FROM user_topics "
                    + "WHERE user_id = :userId AND status = 'ACTIVE' AND embedding IS NOT NULL "
                    + "ORDER BY embedding <=> CAST(:vector AS vector) LIMIT :limit";

    private final JdbcClient jdbc;

    @Override
    public List<NearTopic> nearestActiveTopics(UUID userId, float[] vector, int limit) {
        return jdbc.sql(NEAREST_SQL)
                .param("vector", toPgVectorLiteral(vector))
                .param("userId", userId)
                .param("limit", limit)
                .query((rs, rowNum) -> new NearTopic(rs.getObject("topic_id", UUID.class), rs.getDouble("similarity")))
                .list();
    }

    @Override
    public void saveEmbedding(UUID topicId, float[] vector) {
        jdbc.sql("UPDATE user_topics SET embedding = CAST(:vector AS vector) WHERE topic_id = :topicId")
                .param("vector", toPgVectorLiteral(vector))
                .param("topicId", topicId)
                .update();
    }

    static String toPgVectorLiteral(float[] vector) {
        return IntStream.range(0, vector.length)
                .mapToObj(i -> Float.toString(vector[i]))
                .collect(Collectors.joining(",", "[", "]"));
    }
}
