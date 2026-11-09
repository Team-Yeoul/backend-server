package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort;
import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort.Judgment;
import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelation;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BranchRelationAnalyzerTest {

    @Mock MemoryStorePort store;
    @Mock ChatMessageRepositoryPort messages;
    @Mock BranchRelationJudgePort judge;
    @Mock BranchRelationStorePort relations;

    BranchRelationAnalyzer analyzer;

    final UUID session = UUID.randomUUID();
    final UUID branch = UUID.randomUUID();
    final UUID topic = UUID.randomUUID();
    final LocalDateTime t = LocalDateTime.of(2026, 11, 9, 10, 0);

    @BeforeEach
    void setup() {
        analyzer = new BranchRelationAnalyzer(store, messages, judge, relations);
        lenient().when(store.findTopic(topic)).thenReturn(Optional.of(new UserTopic(topic, UUID.randomUUID(), "진로",
                null, TopicStatus.ACTIVE, null, "analysis-v1", t, t, t, t)));
    }

    private TopicOccurrence occurrenceOn(UUID branchId, UUID sideThread) {
        return new TopicOccurrence(UUID.randomUUID(), topic, session, branchId, sideThread, "요약", 1.0, t, t, "analysis-v1");
    }

    private void userMessage(UUID branchId, String text) {
        UUID messageId = UUID.randomUUID();
        UUID revisionId = UUID.randomUUID();
        ChatMessage m = ChatMessage.builder().messageId(messageId).sessionId(session).branchId(branchId)
                .role(ChatRole.USER).activeRevisionId(revisionId).createdAt(t).build();
        lenient().when(messages.findRevisionById(revisionId)).thenReturn(Optional.of(MessageRevision.builder()
                .revisionId(revisionId).messageId(messageId).revisionNo(1).content(text).createdAt(t).build()));
        byBranch.computeIfAbsent(branchId, k -> new java.util.ArrayList<>()).add(m);
    }

    private final java.util.Map<UUID, List<ChatMessage>> byBranch = new java.util.HashMap<>();

    @BeforeEach
    void branchMessages() {
        lenient().when(messages.findByBranchId(any()))
                .thenAnswer(inv -> byBranch.getOrDefault(inv.getArgument(0), List.of()));
    }

    @Test
    void sameTopicInAnotherBranchIsJudgedAndStored() {
        UUID other = UUID.randomUUID();
        given(store.findOccurrencesByTopic(topic)).willReturn(List.of(occurrenceOn(other, null)));
        userMessage(branch, "개발자가 되고 싶어");
        userMessage(other, "사실 잘 모르겠어");
        given(judge.judge(anyString(), anyString(), anyString())).willReturn(
                new Judgment(BranchRelationType.UNCERTAINTY, 0.8, "확신이 없다"));

        analyzer.analyze(session, branch, null, Set.of(topic));

        ArgumentCaptor<BranchRelation> saved = ArgumentCaptor.forClass(BranchRelation.class);
        verify(relations).save(saved.capture());
        BranchRelation r = saved.getValue();
        assertThat(r.type()).isEqualTo(BranchRelationType.UNCERTAINTY);
        assertThat(r.branchAId().compareTo(r.branchBId())).isLessThan(0);
        assertThat(Set.of(r.branchAId(), r.branchBId())).containsExactlyInAnyOrder(branch, other);
    }

    @Test
    void exploratoryJudgmentIsNotStored() {
        UUID other = UUID.randomUUID();
        given(store.findOccurrencesByTopic(topic)).willReturn(List.of(occurrenceOn(other, null)));
        userMessage(branch, "진로 고민");
        userMessage(other, "대학 입시");
        given(judge.judge(anyString(), anyString(), anyString())).willReturn(
                new Judgment(BranchRelationType.EXPLORATORY, 0.9, "탐색 확장"));

        analyzer.analyze(session, branch, null, Set.of(topic));

        verify(relations, never()).save(any());
    }

    @Test
    void sideThreadBatchesAreNotBranchAnalyzed() {
        analyzer.analyze(session, branch, UUID.randomUUID(), Set.of(topic));

        verify(store, never()).findOccurrencesByTopic(any());
    }

    @Test
    void atMostTwoPairsAreJudgedPerBatch() {
        List<TopicOccurrence> others = List.of(occurrenceOn(UUID.randomUUID(), null), occurrenceOn(UUID.randomUUID(), null),
                occurrenceOn(UUID.randomUUID(), null));
        given(store.findOccurrencesByTopic(topic)).willReturn(others);
        userMessage(branch, "a");
        for (TopicOccurrence o : others) userMessage(o.branchId(), "b");
        given(judge.judge(anyString(), anyString(), anyString())).willReturn(
                new Judgment(BranchRelationType.CHANGE, 0.7, "변화"));

        analyzer.analyze(session, branch, null, Set.of(topic));

        verify(judge, org.mockito.Mockito.times(BranchRelationAnalyzer.MAX_PAIRS_PER_BATCH))
                .judge(anyString(), anyString(), anyString());
    }

    @Test
    void occurrencesOfOtherSessionsAndSideThreadsAreIgnored() {
        given(store.findOccurrencesByTopic(topic)).willReturn(List.of(
                new TopicOccurrence(UUID.randomUUID(), topic, UUID.randomUUID(), UUID.randomUUID(), null, "x", 1, t, t, "v"),
                occurrenceOn(UUID.randomUUID(), UUID.randomUUID())));

        analyzer.analyze(session, branch, null, Set.of(topic));

        verify(judge, never()).judge(any(), any(), any());
    }

    @Test
    void emptyExcerptSkipsThePairWithoutJudging() {
        UUID other = UUID.randomUUID();
        given(store.findOccurrencesByTopic(topic)).willReturn(List.of(occurrenceOn(other, null)));

        analyzer.analyze(session, branch, null, Set.of(topic));

        verify(judge, never()).judge(any(), any(), any());
    }

    @Test
    void canonicalOrderIsStableRegardlessOfWhichBranchWasTheBatch() {
        UUID x = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID y = UUID.fromString("00000000-0000-0000-0000-000000000002");
        BranchRelation a = BranchRelation.canonical(UUID.randomUUID(), session, y, x, topic,
                BranchRelationType.CHANGE, 0.5, "", "v", t);
        assertThat(a.branchAId()).isEqualTo(x);
        assertThat(a.branchBId()).isEqualTo(y);
    }

}
