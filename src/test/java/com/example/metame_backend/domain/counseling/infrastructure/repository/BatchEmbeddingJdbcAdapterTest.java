package com.example.metame_backend.domain.counseling.infrastructure.repository;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 벡터 리터럴 형식만 검증한다. 실제 UPDATE(CAST AS vector)는 pgvector가 있는 PostgreSQL에서만 확인할 수 있다. */
class BatchEmbeddingJdbcAdapterTest {

    @Test
    void vectorIsWrittenAsPgvectorLiteral() {
        assertThat(BatchEmbeddingJdbcAdapter.toPgVectorLiteral(new float[]{0.5f, -1.0f, 2.0f}))
                .isEqualTo("[0.5,-1.0,2.0]");
    }

    @Test
    void singleElementHasNoSeparator() {
        assertThat(BatchEmbeddingJdbcAdapter.toPgVectorLiteral(new float[]{0.25f})).isEqualTo("[0.25]");
    }
}
