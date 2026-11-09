package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicMergePlanner;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 주제 병합 (명세 §38). B를 A로 합친다. 계획은 TopicMergePlanner가 세우고, 여기서는 저장만 한다.
 *
 * 명세의 "영향받은 파생 데이터 dirty" 대신, B에 연결된 메시지 주제 연결을 A로 옮긴다.
 * 검색은 메시지의 주제로 그래프 점수를 계산하므로, 옮기지 않으면 병합된 주제의 기억이 검색에서 사라진다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TopicMergeService {

    /** 병합으로 옮긴 메시지 연결의 관련도. 원래 값을 읽는 포트가 없어 1.0으로 둔다. */
    static final double RELINKED_RELEVANCE = 1.0;

    private final MemoryStorePort store;

    public TopicMergePlanner.Plan merge(UUID userId, UUID sourceTopicId, UUID targetTopicId) {
        UserTopic source = ownedTopic(userId, sourceTopicId);
        UserTopic target = ownedTopic(userId, targetTopicId);

        Map<UUID, UUID> mergedInto = new HashMap<>();
        for (UserTopic topic : store.findAllTopics(userId)) {
            if (topic.mergedIntoTopicId() != null) {
                mergedInto.put(topic.topicId(), topic.mergedIntoTopicId());
            }
        }
        TopicMergePlanner.Plan plan = TopicMergePlanner.plan(source.topicId(), target.topicId(), mergedInto,
                store.findRelationsByUser(userId));
        if (plan.isNoop()) {
            log.debug("Topic merge skipped: already the same canonical topic");
            return plan;
        }

        plan.relationsToDelete().forEach(store::deleteRelation);
        plan.relationsToAdd().forEach(store::saveRelation);
        LocalDateTime now = LocalDateTime.now();
        for (UUID repointId : plan.repointTopicIds()) {
            store.findTopic(repointId).ifPresent(topic -> store.saveTopic(withMerge(topic, plan.survivorId(), now)));
        }
        store.saveTopic(withMerge(ownedTopic(userId, plan.mergedId()), plan.survivorId(), now));
        for (UUID messageId : store.findMessageIdsByTopic(plan.mergedId())) {
            store.linkMessageTopic(messageId, plan.survivorId(), RELINKED_RELEVANCE);
        }
        log.info("Topic merged: source={}, survivor={}, relationsAdded={}", plan.mergedId(), plan.survivorId(),
                plan.relationsToAdd().size());
        return plan;
    }

    private UserTopic ownedTopic(UUID userId, UUID topicId) {
        return store.findTopic(topicId)
                .filter(topic -> topic.userId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "주제를 찾을 수 없습니다."));
    }

    private static UserTopic withMerge(UserTopic topic, UUID survivorId, LocalDateTime now) {
        return new UserTopic(topic.topicId(), topic.userId(), topic.title(), topic.summary(), TopicStatus.MERGED,
                survivorId, topic.analysisVersion(), topic.firstObservedAt(), topic.lastObservedAt(),
                topic.createdAt(), now);
    }
}
