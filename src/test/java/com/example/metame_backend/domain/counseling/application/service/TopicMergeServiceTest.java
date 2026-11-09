package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TopicMergeServiceTest {

    @Mock MemoryStorePort store;

    TopicMergeService service;

    final UUID userId = UUID.randomUUID();
    final UUID a = UUID.randomUUID();
    final UUID b = UUID.randomUUID();
    final UUID c = UUID.randomUUID();
    final UUID messageId = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.of(2026, 11, 9, 10, 0);

    @BeforeEach
    void setup() {
        service = new TopicMergeService(store);
    }

    private UserTopic topic(UUID id, UUID owner) {
        return new UserTopic(id, owner, "주제", null, TopicStatus.ACTIVE, null, "analysis-v1", now, now, now, now);
    }

    @Test
    void mergeMovesRelationsMarksSourceMergedAndRelinksMessages() {
        given(store.findTopic(b)).willReturn(Optional.of(topic(b, userId)));
        given(store.findTopic(a)).willReturn(Optional.of(topic(a, userId)));
        given(store.findAllTopics(userId)).willReturn(List.of(topic(a, userId), topic(b, userId)));
        TopicRelation outgoing = new TopicRelation(UUID.randomUUID(), b, c, RelationType.INFLUENCES, 0.8, "s",
                "analysis-v1", now);
        given(store.findRelationsByUser(userId)).willReturn(List.of(outgoing));
        given(store.findMessageIdsByTopic(b)).willReturn(List.of(messageId));

        var plan = service.merge(userId, b, a);

        assertThat(plan.isNoop()).isFalse();
        verify(store).deleteRelation(outgoing.relationId());
        ArgumentCaptor<TopicRelation> added = ArgumentCaptor.forClass(TopicRelation.class);
        verify(store).saveRelation(added.capture());
        assertThat(added.getValue().fromTopicId()).isEqualTo(a);
        ArgumentCaptor<UserTopic> saved = ArgumentCaptor.forClass(UserTopic.class);
        verify(store).saveTopic(saved.capture());
        assertThat(saved.getValue().topicId()).isEqualTo(b);
        assertThat(saved.getValue().status()).isEqualTo(TopicStatus.MERGED);
        assertThat(saved.getValue().mergedIntoTopicId()).isEqualTo(a);
        verify(store).linkMessageTopic(messageId, a, TopicMergeService.RELINKED_RELEVANCE);
    }

    @Test
    void mergingIntoItselfTouchesNothing() {
        given(store.findTopic(a)).willReturn(Optional.of(topic(a, userId)));
        given(store.findAllTopics(userId)).willReturn(List.of(topic(a, userId)));
        given(store.findRelationsByUser(userId)).willReturn(List.of());

        assertThat(service.merge(userId, a, a).isNoop()).isTrue();
        verify(store, never()).saveTopic(any());
        verify(store, never()).deleteRelation(any());
    }

    @Test
    void otherUsersTopicLooksNotFoundAndNothingIsWritten() {
        given(store.findTopic(b)).willReturn(Optional.of(topic(b, UUID.randomUUID())));

        assertThatThrownBy(() -> service.merge(userId, b, a))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
        verify(store, never()).saveTopic(any());
    }
}
