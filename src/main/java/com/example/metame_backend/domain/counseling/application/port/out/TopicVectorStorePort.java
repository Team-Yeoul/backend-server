package com.example.metame_backend.domain.counseling.application.port.out;

import java.util.List;
import java.util.UUID;

/** 주제 임베딩 저장과 근접 검색 포트 (pgvector). */
public interface TopicVectorStorePort {

    /** 사용자의 활성 주제 중 벡터와 가까운 순서로 최대 limit개. similarity는 코사인 유사도다. */
    List<NearTopic> nearestActiveTopics(UUID userId, float[] vector, int limit);

    void saveEmbedding(UUID topicId, float[] vector);

    record NearTopic(UUID topicId, double similarity) {}
}
