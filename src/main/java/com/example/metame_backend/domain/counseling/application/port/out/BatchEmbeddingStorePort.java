package com.example.metame_backend.domain.counseling.application.port.out;

import java.util.UUID;

/** 배치 임베딩 저장소. 벡터 컬럼은 JPA 엔티티에 매핑하지 않고 이 포트를 통해서만 쓴다. */
public interface BatchEmbeddingStorePort {
    void save(UUID batchId, float[] embedding);
    /** 임베딩할 내용이 없는 배치를 PENDING에서 빼낸다. 벡터는 비워 둔다. */
    void markDoneWithoutEmbedding(UUID batchId);
}
