package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.BatchEmbeddingStorePort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * pgvector 컬럼 쓰기. JPA가 vector 타입을 다루지 못하므로 SQL로 쓴다.
 * 배치 상태를 DONE으로 바꾸는 것도 같은 UPDATE에서 한다.
 */
@Repository
@RequiredArgsConstructor
public class BatchEmbeddingJdbcAdapter implements BatchEmbeddingStorePort {

    private static final String SAVE_SQL =
            "UPDATE ai_chat_batches SET embedding = CAST(:vector AS vector), embedding_state = 'DONE' "
                    + "WHERE batch_id = :batchId";

    private final JdbcClient jdbc;

    @Override
    public void save(UUID batchId, float[] embedding) {
        int updated = jdbc.sql(SAVE_SQL)
                .param("vector", toPgVectorLiteral(embedding))
                .param("batchId", batchId)
                .update();
        if (updated != 1) {
            throw new IllegalStateException("임베딩 저장 대상 배치를 찾을 수 없습니다: " + batchId);
        }
    }

    @Override
    public void markDoneWithoutEmbedding(UUID batchId) {
        jdbc.sql("UPDATE ai_chat_batches SET embedding_state = 'DONE' WHERE batch_id = :batchId")
                .param("batchId", batchId)
                .update();
    }

    // pgvector 입력 형식: [0.1,0.2,...]
    static String toPgVectorLiteral(float[] vector) {
        return IntStream.range(0, vector.length)
                .mapToObj(i -> Float.toString(vector[i]))
                .collect(Collectors.joining(",", "[", "]"));
    }
}
