package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalysisResult;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.InsightCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.RelationCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.TopicCandidate;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.MemoryMath;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.application.port.out.TopicSummaryPort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelationRules;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserStatementKind;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemoryAnalysisServiceTest {

    @Mock ChatBatchRepositoryPort batches;
    @Mock ChatSessionRepositoryPort sessions;
    @Mock ChatMessageRepositoryPort messages;
    @Mock MemoryAnalyzerPort analyzer;
    final FakeMemoryStore store = new FakeMemoryStore();
    MemoryAnalysisService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionA = UUID.randomUUID();
    final UUID sessionB = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final LocalDateTime t0 = LocalDateTime.of(2026, 10, 26, 10, 0);
    final Map<UUID, ChatMessage> messageById = new HashMap<>();
    final TopicMatcher topicMatcher = mock(TopicMatcher.class);
    final TopicSummaryPort topicSummaries = mock(TopicSummaryPort.class);
    final TopicRefinementPort topicRefiner = mock(TopicRefinementPort.class);

    @BeforeEach
    void setup() {
        TransactionTemplate tx = mock(TransactionTemplate.class);
        // 트랜잭션은 콜백을 그대로 실행하는 것으로 대체한다
        lenient().doAnswer(inv -> {
            ((java.util.function.Consumer<Object>) inv.getArgument(0)).accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
        lenient().when(sessions.findById(any())).thenAnswer(inv -> Optional.of(ChatSession.builder()
                .sessionId(inv.getArgument(0)).userId(userId).title("t").createdAt(t0).updatedAt(t0).build()));
        lenient().when(messages.findById(any())).thenAnswer(inv -> Optional.ofNullable(messageById.get(inv.getArgument(0))));
        service = new MemoryAnalysisService(store, batches, sessions, messages, analyzer, tx, topicMatcher, topicSummaries, topicRefiner, mock(BranchRelationAnalyzer.class));
    }

    /** 배치를 만들고, 메시지를 순서대로 등록한다. */
    private ChatBatch batch(UUID sessionId, List<ChatMessage> contents) {
        ChatBatch batch = ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                .status(ChatBatchStatus.CLOSED).embeddingState(BatchEmbeddingState.DONE)
                .createdAt(t0).updatedAt(t0.plusMinutes(5)).build();
        for (ChatMessage message : contents) {
            messageById.put(message.getMessageId(), message);
        }
        return batch;
    }

    private ChatMessage message(UUID sessionId, ChatRole role) {
        UUID messageId = UUID.randomUUID();
        return ChatMessage.builder().messageId(messageId).sessionId(sessionId).branchId(branchId)
                .role(role).activeRevisionId(UUID.randomUUID()).createdAt(t0).build();
    }

    private AnalyzedMessage input(int index, ChatMessage message) {
        return new AnalyzedMessage(index, message.getMessageId(), message.getRole() == ChatRole.USER, "내용" + index);
    }

    private void run(ChatBatch batch, List<AnalyzedMessage> input, AnalysisResult result) {
        service.apply(batch, input, result);
    }

    @Nested
    class Topics {

        @Test
        void sameTopicWithDifferentCaseAndSpacingIsOneTopic() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            ChatMessage m2 = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m1, m2));
            run(b, List.of(input(0, m1), input(1, m2)), new AnalysisResult(
                    List.of(new TopicCandidate("Career  Change", "진로", List.of(0)),
                            new TopicCandidate("career change", "진로 변경", List.of(1))),
                    List.of(), List.of()));

            assertThat(store.topics.values()).hasSize(1);
        }

        @Test
        void existingActiveTopicIsReusedAcrossBatches() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            ChatBatch first = batch(sessionA, List.of(m1));
            run(first, List.of(input(0, m1)), new AnalysisResult(
                    List.of(new TopicCandidate("운동", "요약", List.of(0))), List.of(), List.of()));
            ChatMessage m2 = message(sessionB, ChatRole.USER);
            ChatBatch second = batch(sessionB, List.of(m2));
            run(second, List.of(input(0, m2)), new AnalysisResult(
                    List.of(new TopicCandidate("운동", "다시", List.of(0))), List.of(), List.of()));

            assertThat(store.topics.values()).hasSize(1);
            // 주제는 두 세션에 걸친 하나, 출현은 배치마다 하나씩
            assertThat(store.occurrences).hasSize(2);
        }

        @Test
        void topicGetsOneOccurrencePerBatchEvenIfMentionedTwice() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m1));
            run(b, List.of(input(0, m1)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "a", List.of(0)), new TopicCandidate("수면", "b", List.of(0))),
                    List.of(), List.of()));

            assertThat(store.occurrences).hasSize(1);
            assertThat(store.occurrences.get(0).sessionId()).isEqualTo(sessionA);
        }

        @Test
        void blankTopicTitleIsSkipped() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1)), List.of(input(0, m1)), new AnalysisResult(
                    List.of(new TopicCandidate("   ", "x", List.of(0))), List.of(), List.of()));

            assertThat(store.topics).isEmpty();
        }

        @Test
        void messageLinkedToTopicIsRecorded() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1)), List.of(input(0, m1)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "요약", List.of(0))), List.of(), List.of()));

            assertThat(store.messageTopicLinks).containsKey(m1.getMessageId());
        }
    }

    @Nested
    class Insights {

        @Test
        void userEvidenceCreatesSupportingInsightWithWeightAndConfidence() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "아침형 사람", EvidencePolarity.SUPPORT, 0.8, 0)),
                    List.of()));

            UserInsight insight = store.insights.values().iterator().next();
            InsightEvidence evidence = store.evidence.get(0);
            assertThat(evidence.weight()).isCloseTo(0.8, within(1e-9));
            assertThat(insight.confidence()).isCloseTo((0.8 + 1) / (0.8 + 2), within(1e-9));
            assertThat(insight.status()).isEqualTo(InsightStatus.ACTIVE);
        }

        // DB CHECK(V32): 근거의 출처는 정확히 하나만 non-null이어야 한다. 분석 근거의 출처는 메시지다 (§27).
        @Test
        void analysisEvidenceHasExactlyOneSourceMessageAndTheBatchAsIndependenceGroup() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m));
            run(b, List.of(input(0, m)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "아침형 사람", EvidencePolarity.SUPPORT, 0.8, 0)),
                    List.of()));

            InsightEvidence evidence = store.evidence.get(0);
            assertThat(evidence.messageId()).isEqualTo(m.getMessageId());
            assertThat(evidence.batchId()).isNull();
            assertThat(evidence.userStatementKind()).isNull();
            assertThat(evidence.independenceGroupId()).isEqualTo(b.getBatchId());
        }

        @Test
        void assistantMessageNeverBecomesEvidence() {
            ChatMessage assistant = message(sessionA, ChatRole.ASSISTANT);
            run(batch(sessionA, List.of(assistant)), List.of(input(0, assistant)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.FACT, "사실", EvidencePolarity.SUPPORT, 1.0, 0)),
                    List.of()));

            assertThat(store.insights).isEmpty();
            assertThat(store.evidence).isEmpty();
        }

        @Test
        void insightPointingToMissingIndexIsIgnored() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.FACT, "사실", EvidencePolarity.SUPPORT, 1.0, 5)),
                    List.of()));

            assertThat(store.evidence).isEmpty();
        }

        @Test
        void repeatedExpressionInSameEventIsDiminished() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            ChatMessage m2 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1, m2)), List.of(input(0, m1), input(1, m2)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 0),
                            new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 1)),
                    List.of()));

            // 같은 배치(사건)의 반복: 첫 근거 1.0, 두 번째 근거 0.5 (독립 계수 1/2)
            assertThat(store.evidence.get(0).weight()).isCloseTo(1.0, within(1e-9));
            assertThat(store.evidence.get(1).weight()).isCloseTo(0.5, within(1e-9));
            assertThat(store.evidence.get(0).independenceGroupId()).isEqualTo(store.evidence.get(1).independenceGroupId());
        }

        @Test
        void differentBatchesAreIndependentEvidence() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1)), List.of(input(0, m1)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 0)), List.of()));
            ChatMessage m2 = message(sessionB, ChatRole.USER);
            run(batch(sessionB, List.of(m2)), List.of(input(0, m2)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 0)), List.of()));

            assertThat(store.insights).hasSize(1);
            assertThat(store.evidence).extracting(InsightEvidence::weight).containsOnly(1.0);
        }

        @Test
        void opposingEvidenceOfEqualWeightMakesInsightContested() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1)), List.of(input(0, m1)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "조용한 곳", EvidencePolarity.SUPPORT, 1.0, 0)),
                    List.of()));
            ChatMessage m2 = message(sessionB, ChatRole.USER);
            run(batch(sessionB, List.of(m2)), List.of(input(0, m2)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "조용한 곳", EvidencePolarity.OPPOSE, 1.0, 0)),
                    List.of()));

            UserInsight insight = store.insights.values().iterator().next();
            assertThat(insight.status()).isEqualTo(InsightStatus.CONTESTED);
            assertThat(insight.confidence()).isCloseTo(0.5, within(1e-9));
        }

        @Test
        void supersededInsightIsNotRevivedByInference() {
            // §34: 사용자가 정정해 대체된 기억을 AI가 같은 문장으로 다시 뽑아도 되살리지 않는다
            UserInsight old = new UserInsight(UUID.randomUUID(), userId, InsightType.PREFERENCE, "조용한 곳",
                    0.9, 0, InsightStatus.SUPERSEDED, "user-correction", t0, t0, t0, t0);
            store.insights.put(old.insightId(), old);
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "조용한 곳", EvidencePolarity.SUPPORT, 1.0, 0)),
                    List.of()));

            assertThat(store.insights.get(old.insightId()).status()).isEqualTo(InsightStatus.SUPERSEDED);
            assertThat(store.evidence).isEmpty();
        }

        @Test
        void userStatedInsightIsNotContestedByInferenceOpposition() {
            // §34: 사용자 진술이 있으면 AI 추론의 반대 근거가 상태를 CONTESTED로 바꾸지 못한다
            UserInsight stated = new UserInsight(UUID.randomUUID(), userId, InsightType.PREFERENCE, "조용한 곳",
                    0.9, 0, InsightStatus.ACTIVE, "user-correction", t0, t0, t0, t0);
            store.insights.put(stated.insightId(), stated);
            store.evidence.add(new InsightEvidence(UUID.randomUUID(), stated.insightId(), null, null,
                    EvidencePolarity.SUPPORT, 1.0, 1.0, UUID.randomUUID(), 1.0, t0,
                    UserStatementKind.EXPLICIT_STATEMENT));
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "조용한 곳", EvidencePolarity.OPPOSE, 1.0, 0)),
                    List.of()));

            UserInsight after = store.insights.get(stated.insightId());
            assertThat(after.status()).isEqualTo(InsightStatus.ACTIVE);
            assertThat(after.confidence()).isGreaterThanOrEqualTo(MemoryMath.USER_STATED_CONFIDENCE);
        }

        @Test
        void stabilityGrowsWithSupportAcrossSessions() {
            List<ChatMessage> all = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                UUID session = UUID.randomUUID();
                ChatMessage m = message(session, ChatRole.USER);
                all.add(m);
                run(batch(session, List.of(m)), List.of(input(0, m)), new AnalysisResult(List.of(),
                        List.of(new InsightCandidate(InsightType.VALUE, "가족 중요", EvidencePolarity.SUPPORT, 1.0, 0)),
                        List.of()));
            }

            UserInsight insight = store.insights.values().iterator().next();
            // 근거 5개, 서로 다른 세션 5개 → 지속성 1, 다양성 1
            assertThat(insight.stability()).isCloseTo(1.0, within(1e-9));
        }

        @Test
        void lastReinforcedIsOnlyUpdatedBySupport() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m1)), List.of(input(0, m1)), new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.FACT, "사실", EvidencePolarity.OPPOSE, 1.0, 0)), List.of()));

            assertThat(store.insights.values().iterator().next().lastReinforcedAt()).isEqualTo(t0);
        }
    }

    @Nested
    class Relations {

        @Test
        void relationBetweenKnownTopicsIsStoredInCanonicalForm() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "a", List.of(0)), new TopicCandidate("피로", "b", List.of(0))),
                    List.of(),
                    List.of(new RelationCandidate("피로", "수면", RelationType.RELATED, 0.7, "관련"))));

            assertThat(store.relations).hasSize(1);
            TopicRelation r = store.relations.get(0);
            assertThat(r.relationType()).isEqualTo(RelationType.RELATED);
            assertThat(r.confidence()).isCloseTo(0.7, within(1e-9));
        }

        @Test
        void relationToUnknownTopicIsSkipped() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "a", List.of(0))), List.of(),
                    List.of(new RelationCandidate("수면", "없는 주제", RelationType.INFLUENCES, 0.5, "x"))));

            assertThat(store.relations).isEmpty();
        }

        @Test
        void selfRelationIsSkipped() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "a", List.of(0))), List.of(),
                    List.of(new RelationCandidate("수면", "수면", RelationType.RELATED, 0.5, "x"))));

            assertThat(store.relations).isEmpty();
        }

        @Test
        void duplicateRelationIsNotStoredTwice() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            RelationCandidate rel = new RelationCandidate("수면", "피로", RelationType.INFLUENCES, 0.5, "x");
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(
                    List.of(new TopicCandidate("수면", "a", List.of(0)), new TopicCandidate("피로", "b", List.of(0))),
                    List.of(), List.of(rel, rel)));

            assertThat(store.relations).hasSize(1);
        }

        @Test
        void subtopicThatWouldCloseACycleIsRejected() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            run(batch(sessionA, List.of(m)), List.of(input(0, m)), new AnalysisResult(
                    List.of(new TopicCandidate("A", "a", List.of(0)), new TopicCandidate("B", "b", List.of(0))),
                    List.of(),
                    List.of(new RelationCandidate("A", "B", RelationType.SUBTOPIC, 0.9, "A ⊃ B"),
                            new RelationCandidate("B", "A", RelationType.SUBTOPIC, 0.9, "B ⊃ A (순환)"))));

            assertThat(store.relations).hasSize(1);
            assertThat(store.relations.get(0).relationType()).isEqualTo(RelationType.SUBTOPIC);
        }
    }

    @Nested
    class Lifecycle {

        @Test
        void analyzedBatchIsMarkedWithVersion() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m));
            run(b, List.of(input(0, m)), AnalysisResult.empty());

            verify(batches).saveAnalysisVersion(b.getBatchId(), MemoryAnalysisService.ANALYSIS_VERSION);
        }

        @Test
        void openBatchIsNeverAnalyzed() {
            UUID batchId = UUID.randomUUID();
            given(batches.findById(batchId)).willReturn(Optional.of(ChatBatch.builder().batchId(batchId)
                    .sessionId(sessionA).branchId(branchId).status(ChatBatchStatus.OPEN)
                    .embeddingState(BatchEmbeddingState.PENDING).createdAt(t0).updatedAt(t0).build()));

            assertThatThrownBy(() -> service.analyzeBatch(batchId)).isInstanceOf(IllegalStateException.class);
            verify(analyzer, never()).analyze(any());
        }

        @Test
        void analyzerFailureLeavesBatchUnmarked() {
            UUID batchId = UUID.randomUUID();
            given(batches.findById(batchId)).willReturn(Optional.of(ChatBatch.builder().batchId(batchId)
                    .sessionId(sessionA).branchId(branchId).status(ChatBatchStatus.CLOSED)
                    .embeddingState(BatchEmbeddingState.DONE).createdAt(t0).updatedAt(t0).build()));
            given(batches.findMessageIds(batchId)).willReturn(List.of());
            given(analyzer.analyze(any())).willThrow(new RuntimeException("LLM down"));

            assertThatThrownBy(() -> service.analyzeBatch(batchId)).isInstanceOf(RuntimeException.class);
            verify(batches, never()).saveAnalysisVersion(any(), anyString());
        }

        @Test
        void inputKeepsOnlyMessagesWithContentAndMarksRoles() {
            ChatMessage user = message(sessionA, ChatRole.USER);
            ChatMessage blank = message(sessionA, ChatRole.ASSISTANT);
            messageById.put(user.getMessageId(), user);
            messageById.put(blank.getMessageId(), blank);
            given(messages.findRevisionById(user.getActiveRevisionId())).willReturn(Optional.of(
                    MessageRevision.builder().revisionId(user.getActiveRevisionId()).messageId(user.getMessageId())
                            .revisionNo(1).content("내용").createdAt(t0).build()));
            given(messages.findRevisionById(blank.getActiveRevisionId())).willReturn(Optional.of(
                    MessageRevision.builder().revisionId(blank.getActiveRevisionId()).messageId(blank.getMessageId())
                            .revisionNo(1).content("  ").createdAt(t0).build()));
            ChatBatch b = batch(sessionA, List.of());
            given(batches.findMessageIds(b.getBatchId())).willReturn(List.of(user.getMessageId(), blank.getMessageId()));

            List<AnalyzedMessage> input = service.loadInput(b);

            assertThat(input).hasSize(1);
            assertThat(input.get(0).fromUser()).isTrue();
            assertThat(input.get(0).content()).isEqualTo("내용");
        }
    }

    @Nested
    class SemanticTopics {

        final UUID existingId = UUID.randomUUID();

        @BeforeEach
        void existingExerciseTopic() {
            store.topics.put(existingId, new UserTopic(existingId, userId, "운동", "운동 요약", TopicStatus.ACTIVE, null,
                    MemoryAnalysisService.ANALYSIS_VERSION, t0, t0, t0, t0));
        }

        private UUID analyzeWith(String candidateTitle, TopicMatcher.Decision decision) {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m));
            AnalysisResult result = new AnalysisResult(
                    List.of(new TopicCandidate(candidateTitle, "요약", List.of(0))), List.of(), List.of());
            service.apply(b, List.of(input(0, m)), result, Map.of(MemoryAnalysisService.normalize(candidateTitle), decision));
            return store.occurrences.get(store.occurrences.size() - 1).topicId();
        }

        @Test
        void sameJudgmentReusesTheExistingTopicWithoutCreatingAnother() {
            UUID used = analyzeWith("운동 습관", new TopicMatcher.Decision(TopicJudgment.SAME, existingId, null));

            assertThat(store.topics).hasSize(1);
            assertThat(used).isEqualTo(existingId);
        }

        @Test
        void childOfCreatesNewTopicAsSubtopicOfTheExistingOne() {
            float[] vector = {0.1f, 0.2f};
            UUID used = analyzeWith("요가", new TopicMatcher.Decision(TopicJudgment.CHILD_OF, existingId, vector));

            assertThat(store.topics).hasSize(2);
            assertThat(store.relations).singleElement().satisfies(r -> {
                assertThat(r.relationType()).isEqualTo(RelationType.SUBTOPIC);
                assertThat(r.fromTopicId()).isEqualTo(used);
                assertThat(r.toTopicId()).isEqualTo(existingId);
            });
            verify(topicMatcher).recordEmbedding(used, vector);
        }

        @Test
        void parentOfMakesTheNewTopicTheSuperordinateOne() {
            UUID used = analyzeWith("건강관리", new TopicMatcher.Decision(TopicJudgment.PARENT_OF, existingId, null));

            assertThat(store.relations).singleElement().satisfies(r -> {
                assertThat(r.relationType()).isEqualTo(RelationType.SUBTOPIC);
                assertThat(r.fromTopicId()).isEqualTo(existingId);
                assertThat(r.toTopicId()).isEqualTo(used);
            });
        }

        @Test
        void relatedJudgmentCreatesASymmetricRelatedRelation() {
            UUID used = analyzeWith("스트레스", new TopicMatcher.Decision(TopicJudgment.RELATED, existingId, null));

            TopicRelationRules.Edge canonical = TopicRelationRules.canonical(used, existingId, RelationType.RELATED);
            assertThat(store.relations).singleElement().satisfies(r -> {
                assertThat(r.relationType()).isEqualTo(RelationType.RELATED);
                assertThat(r.fromTopicId()).isEqualTo(canonical.from());
                assertThat(r.toTopicId()).isEqualTo(canonical.to());
            });
        }

        @Test
        void distinctJudgmentCreatesTopicWithoutRelations() {
            analyzeWith("날씨", new TopicMatcher.Decision(TopicJudgment.DISTINCT, null, null));

            assertThat(store.topics).hasSize(2);
            assertThat(store.relations).isEmpty();
        }
    }

    @Nested
    class BatchSummary {

        @Test
        void summaryFromTheAnalysisCallIsStoredOnTheBatch() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m));
            service.apply(b, List.of(input(0, m)),
                    new AnalysisResult(List.of(), List.of(), List.of(), "꾸준한 운동을 고민하는 대화"), Map.of());

            verify(batches).saveBatchSummary(b.getBatchId(), "꾸준한 운동을 고민하는 대화");
        }

        @Test
        void blankSummaryIsNotWritten() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = batch(sessionA, List.of(m));
            service.apply(b, List.of(input(0, m)), new AnalysisResult(List.of(), List.of(), List.of()));

            verify(batches, never()).saveBatchSummary(any(), any());
        }
    }

    @Nested
    class Refinement {

        final UUID parentId = UUID.randomUUID();
        final UUID batchA = UUID.randomUUID();
        final UUID batchB = UUID.randomUUID();
        final UUID messageA = UUID.randomUUID();
        final UUID messageB = UUID.randomUUID();

        @BeforeEach
        void parentWithTwoOccurrences() {
            store.topics.put(parentId, new UserTopic(parentId, userId, "운동", "요약", TopicStatus.ACTIVE, null,
                    MemoryAnalysisService.ANALYSIS_VERSION, t0, t0, t0, t0));
            UUID occA = UUID.randomUUID();
            UUID occB = UUID.randomUUID();
            store.occurrences.add(new TopicOccurrence(occA, parentId, sessionA, branchId, null, "아침 달리기", 1.0, t0, t0,
                    MemoryAnalysisService.ANALYSIS_VERSION));
            store.occurrences.add(new TopicOccurrence(occB, parentId, sessionB, branchId, null, "헬스장 웨이트", 1.0,
                    t0.plusDays(1), t0.plusDays(1), MemoryAnalysisService.ANALYSIS_VERSION));
            store.linkOccurrenceBatch(occA, batchA, 1.0);
            store.linkOccurrenceBatch(occB, batchB, 1.0);
            store.linkMessageTopic(messageA, parentId, 1.0);
            store.linkMessageTopic(messageB, parentId, 1.0);
            lenient().when(batches.findMessageIds(batchA)).thenReturn(List.of(messageA));
            lenient().when(batches.findMessageIds(batchB)).thenReturn(List.of(messageB));
        }

        @Test
        void distinctFlowsBecomeSubtopicsLinkedToTheParentWithTheirMessages() {
            given(topicRefiner.refine(any(), any())).willReturn(new TopicRefinementPort.Decision(true, List.of(
                    new TopicRefinementPort.Subtopic("달리기", "아침 러닝", List.of(0)),
                    new TopicRefinementPort.Subtopic("웨이트", "헬스장 근력", List.of(1)))));

            service.refineTopics(Set.of(parentId));

            UUID running = store.topics.values().stream().filter(t -> t.title().equals("달리기")).findFirst().orElseThrow().topicId();
            assertThat(store.relations).anySatisfy(r -> {
                assertThat(r.relationType()).isEqualTo(RelationType.SUBTOPIC);
                assertThat(r.fromTopicId()).isEqualTo(running);
                assertThat(r.toTopicId()).isEqualTo(parentId);
            });
            assertThat(store.messageTopicLinks.get(messageA)).contains(running);
            assertThat(store.messageTopicLinks.get(messageB)).doesNotContain(running);
            assertThat(store.topics.get(parentId).status()).isEqualTo(TopicStatus.ACTIVE);
        }

        @Test
        void similarFlowsStayOneTopicEvenWithManyOccurrences() {
            given(topicRefiner.refine(any(), any())).willReturn(TopicRefinementPort.Decision.NO_SPLIT);
            int before = store.topics.size();

            service.refineTopics(Set.of(parentId));

            assertThat(store.topics).hasSize(before);
            assertThat(store.relations).isEmpty();
        }

        @Test
        void singleOccurrenceIsNeverJudged() {
            store.occurrences.removeIf(o -> o.localSummary().equals("헬스장 웨이트"));

            service.refineTopics(Set.of(parentId));

            verify(topicRefiner, never()).refine(any(), any());
        }

        @Test
        void subtopicWithAnExistingTitleReusesThatTopic() {
            UUID existing = UUID.randomUUID();
            store.topics.put(existing, new UserTopic(existing, userId, "웨이트", null, TopicStatus.ACTIVE, null,
                    MemoryAnalysisService.ANALYSIS_VERSION, t0, t0, t0, t0));
            given(topicRefiner.refine(any(), any())).willReturn(new TopicRefinementPort.Decision(true, List.of(
                    new TopicRefinementPort.Subtopic("달리기", null, List.of(0)),
                    new TopicRefinementPort.Subtopic("웨이트", null, List.of(1)))));

            service.refineTopics(Set.of(parentId));

            assertThat(store.topics.values().stream().filter(t -> t.title().equals("웨이트")).count()).isEqualTo(1);
            assertThat(store.relations).anySatisfy(r -> assertThat(r.fromTopicId()).isEqualTo(existing));
        }
    }

    @Nested
    class TopicSummaries {

        final UUID topicId = UUID.randomUUID();

        @BeforeEach
        void topic() {
            store.topics.put(topicId, new UserTopic(topicId, userId, "운동", "옛 요약", TopicStatus.ACTIVE, null,
                    MemoryAnalysisService.ANALYSIS_VERSION, t0, t0, t0, t0));
        }

        private void occurrence(String summary) {
            store.occurrences.add(new TopicOccurrence(UUID.randomUUID(), topicId, sessionA, branchId, null, summary,
                    1.0, t0, t0, MemoryAnalysisService.ANALYSIS_VERSION));
        }

        @Test
        void summaryIsRebuiltFromEveryOccurrenceSummary() {
            occurrence("아침마다 달리기");
            occurrence("주말에 요가");
            given(topicSummaries.summarize(any(), any())).willReturn("꾸준히 몸을 움직이는 편이다");

            service.refreshSummaries(Set.of(topicId));

            verify(topicSummaries).summarize("운동", List.of("아침마다 달리기", "주말에 요가"));
            assertThat(store.topics.get(topicId).summary()).isEqualTo("꾸준히 몸을 움직이는 편이다");
        }

        @Test
        void modelFailureKeepsThePreviousSummary() {
            occurrence("아침마다 달리기");
            given(topicSummaries.summarize(any(), any())).willThrow(new RuntimeException("model down"));

            service.refreshSummaries(Set.of(topicId));

            assertThat(store.topics.get(topicId).summary()).isEqualTo("옛 요약");
        }

        @Test
        void topicWithoutOccurrenceSummariesIsLeftAlone() {
            occurrence("  ");

            service.refreshSummaries(Set.of(topicId));

            verify(topicSummaries, never()).summarize(any(), any());
            assertThat(store.topics.get(topicId).summary()).isEqualTo("옛 요약");
        }
    }

    @Nested
    class Rebuild {

        BatchRebuildService rebuild;

        @BeforeEach
        void setupRebuild() {
            TransactionTemplate tx = mock(TransactionTemplate.class);
            lenient().doAnswer(inv -> {
                ((java.util.function.Consumer<Object>) inv.getArgument(0)).accept(null);
                return null;
            }).when(tx).executeWithoutResult(any());
            rebuild = new BatchRebuildService(store, batches, service, tx);
        }

        // 분석 입력은 활성 revision의 내용으로 만들어지므로 각 메시지에 내용을 붙인다
        private void withContent(List<ChatMessage> contents) {
            for (ChatMessage m : contents) {
                MessageRevision revision = MessageRevision.builder().revisionId(m.getActiveRevisionId())
                        .messageId(m.getMessageId()).revisionNo(1).content("내용").createdAt(t0).build();
                lenient().when(messages.findRevisionById(m.getActiveRevisionId())).thenReturn(Optional.of(revision));
            }
        }

        private ChatBatch stored(List<ChatMessage> contents) {
            withContent(contents);
            ChatBatch b = batch(sessionA, contents);
            lenient().when(batches.findById(b.getBatchId())).thenReturn(Optional.of(b));
            lenient().when(batches.findMessageIds(b.getBatchId()))
                    .thenReturn(contents.stream().map(ChatMessage::getMessageId).toList());
            return b;
        }

        @Test
        void rebuildReplacesEvidenceAndDoesNotDoubleCount() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = stored(List.of(m));
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PREFERENCE, "아침형 사람", EvidencePolarity.SUPPORT, 0.8, 0)),
                    List.of()));
            service.analyzeBatch(b.getBatchId());
            UserInsight before = store.insights.values().iterator().next();

            rebuild.rebuild(b.getBatchId());

            assertThat(store.evidence).hasSize(1);
            assertThat(store.insights).hasSize(1);
            UserInsight after = store.insights.values().iterator().next();
            assertThat(after.confidence()).isCloseTo(before.confidence(), within(1e-9));
        }

        @Test
        void rebuildRemovesWhatTheBatchNoLongerSupports() {
            ChatMessage m = message(sessionA, ChatRole.USER);
            ChatBatch b = stored(List.of(m));
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(
                    List.of(new TopicCandidate("미루기", "마감 전 미룸", List.of(0))),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 0.9, 0)),
                    List.of()));
            service.analyzeBatch(b.getBatchId());
            assertThat(store.insights).hasSize(1);
            assertThat(store.occurrences).hasSize(1);
            assertThat(store.messageTopicLinks).isNotEmpty();

            // 재분석 결과가 비어 있으면 이 배치가 만든 기억과 출현은 남지 않는다
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(List.of(), List.of(), List.of()));
            rebuild.rebuild(b.getBatchId());

            assertThat(store.insights).isEmpty();
            assertThat(store.evidence).isEmpty();
            assertThat(store.occurrences).isEmpty();
            assertThat(store.messageTopicLinks).isEmpty();
        }

        @Test
        void rebuildKeepsInsightsThatStillHaveEvidenceFromOtherBatches() {
            ChatMessage m1 = message(sessionA, ChatRole.USER);
            ChatBatch first = stored(List.of(m1));
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 0)), List.of()));
            service.analyzeBatch(first.getBatchId());
            ChatMessage m2 = message(sessionB, ChatRole.USER);
            withContent(List.of(m2));
            ChatBatch second = batch(sessionB, List.of(m2));
            given(batches.findById(second.getBatchId())).willReturn(Optional.of(second));
            given(batches.findMessageIds(second.getBatchId())).willReturn(List.of(m2.getMessageId()));
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(List.of(),
                    List.of(new InsightCandidate(InsightType.PATTERN, "미룸", EvidencePolarity.SUPPORT, 1.0, 0)), List.of()));
            service.analyzeBatch(second.getBatchId());

            // 첫 배치를 다시 만들어도 둘째 배치의 근거가 남아 있으므로 기억은 살아 있다
            given(analyzer.analyze(any())).willReturn(new AnalysisResult(List.of(), List.of(), List.of()));
            rebuild.rebuild(first.getBatchId());

            assertThat(store.insights).hasSize(1);
            assertThat(store.evidence).hasSize(1);
            assertThat(store.evidence.get(0).independenceGroupId()).isEqualTo(second.getBatchId());
            assertThat(store.evidence.get(0).messageId()).isEqualTo(m2.getMessageId());
        }

        @Test
        void openBatchIsNeverRebuilt() {
            ChatBatch open = ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionA).branchId(branchId)
                    .status(ChatBatchStatus.OPEN).embeddingState(BatchEmbeddingState.PENDING).createdAt(t0).updatedAt(t0).build();
            given(batches.findById(open.getBatchId())).willReturn(Optional.of(open));

            assertThatThrownBy(() -> rebuild.rebuild(open.getBatchId())).isInstanceOf(IllegalStateException.class);
            verify(analyzer, never()).analyze(any());
        }
    }

    /** 저장소 계약을 흉내 내는 메모리 구현. 규칙 검증에 필요한 최소 동작만 둔다. */
    static class FakeMemoryStore implements MemoryStorePort {
        final Map<UUID, UserTopic> topics = new HashMap<>();
        final List<TopicOccurrence> occurrences = new ArrayList<>();
        final Map<UUID, List<UUID>> messageTopicLinks = new HashMap<>();
        final List<TopicRelation> relations = new ArrayList<>();
        final Map<UUID, UserInsight> insights = new HashMap<>();
        final List<InsightEvidence> evidence = new ArrayList<>();

        @Override public UserTopic saveTopic(UserTopic topic) { topics.put(topic.topicId(), topic); return topic; }
        @Override public Optional<UserTopic> findTopic(UUID topicId) { return Optional.ofNullable(topics.get(topicId)); }
        @Override public Optional<UserTopic> findActiveTopicByTitle(UUID userId, String key) {
            return topics.values().stream()
                    .filter(t -> t.userId().equals(userId) && t.status().name().equals("ACTIVE")
                            && key.equals(t.title().strip().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT)))
                    .findFirst();
        }
        @Override public List<UserTopic> findActiveTopics(UUID userId) {
            return topics.values().stream().filter(t -> t.userId().equals(userId)).collect(Collectors.toList());
        }
        @Override public void linkMessageTopic(UUID messageId, UUID topicId, double relevance) {
            messageTopicLinks.computeIfAbsent(messageId, k -> new ArrayList<>()).add(topicId);
        }
        @Override public TopicOccurrence saveOccurrence(TopicOccurrence occurrence) { occurrences.add(occurrence); return occurrence; }
        final Map<UUID, Set<UUID>> occurrenceBatchLinks = new HashMap<>();
        @Override public void linkOccurrenceBatch(UUID occurrenceId, UUID batchId, double relevance) {
            occurrenceBatchLinks.computeIfAbsent(occurrenceId, k -> new HashSet<>()).add(batchId);
        }
        @Override public List<InsightEvidence> findEvidenceByBatch(UUID batchId) {
            return evidence.stream().filter(e -> batchId.equals(e.independenceGroupId())).toList();
        }
        @Override public void deleteEvidence(UUID evidenceId) { evidence.removeIf(e -> e.evidenceId().equals(evidenceId)); }
        @Override public List<UUID> findOccurrenceIdsByBatch(UUID batchId) {
            return occurrenceBatchLinks.entrySet().stream().filter(e -> e.getValue().contains(batchId))
                    .map(Map.Entry::getKey).toList();
        }
        @Override public void unlinkOccurrenceBatch(UUID occurrenceId, UUID batchId) {
            occurrenceBatchLinks.getOrDefault(occurrenceId, new HashSet<>()).remove(batchId);
        }
        @Override public long countOccurrenceBatches(UUID occurrenceId) {
            return occurrenceBatchLinks.getOrDefault(occurrenceId, Set.of()).size();
        }
        @Override public void deleteOccurrence(UUID occurrenceId) {
            occurrences.removeIf(o -> o.occurrenceId().equals(occurrenceId));
            occurrenceBatchLinks.remove(occurrenceId);
        }
        @Override public void deleteMessageTopicLinks(UUID messageId) { messageTopicLinks.remove(messageId); }
        @Override public List<UUID> findTopicIdsByMessage(UUID messageId) { return messageTopicLinks.getOrDefault(messageId, List.of()); }
        @Override public List<TopicRelation> findRelationsByUser(UUID userId) { return relations; }
        @Override public List<UserTopic> findAllTopics(UUID userId) {
            return topics.values().stream().filter(t -> t.userId().equals(userId)).collect(Collectors.toList());
        }
        @Override public List<UUID> findMessageIdsByTopic(UUID topicId) {
            return messageTopicLinks.entrySet().stream().filter(e -> e.getValue().contains(topicId))
                    .map(Map.Entry::getKey).toList();
        }
        @Override public Set<UUID> findSideThreadIdsOfInsight(UUID insightId) { return Set.of(); }
        @Override public List<UUID> findBatchIdsByOccurrence(UUID occurrenceId) {
            return occurrenceBatchLinks.getOrDefault(occurrenceId, Set.of()).stream().toList();
        }
        @Override public List<TopicOccurrence> findOccurrencesByTopic(UUID topicId) {
            return occurrences.stream().filter(o -> o.topicId().equals(topicId)).toList();
        }
        @Override public void deleteRelation(UUID relationId) { relations.removeIf(r -> r.relationId().equals(relationId)); }
        @Override public Optional<TopicRelation> findRelation(UUID from, UUID to, RelationType type) {
            return relations.stream().filter(r -> r.fromTopicId().equals(from) && r.toTopicId().equals(to)
                    && r.relationType() == type).findFirst();
        }
        @Override public List<TopicRelation> findSubtopicRelations(UUID userId) {
            return relations.stream().filter(r -> r.relationType() == RelationType.SUBTOPIC).toList();
        }
        @Override public TopicRelation saveRelation(TopicRelation relation) { relations.add(relation); return relation; }
        @Override public UserInsight saveInsight(UserInsight insight) { insights.put(insight.insightId(), insight); return insight; }
        @Override public Optional<UserInsight> findInsight(UUID userId, InsightType type, String content) {
            return insights.values().stream().filter(i -> i.userId().equals(userId)
                    && i.insightType() == type && i.content().equals(content)).findFirst();
        }
        @Override public Optional<UserInsight> findInsightById(UUID insightId) { return Optional.ofNullable(insights.get(insightId)); }
        @Override public InsightEvidence saveEvidence(InsightEvidence item) { evidence.add(item); return item; }
        @Override public List<InsightEvidence> findEvidence(UUID insightId) {
            return evidence.stream().filter(e -> e.insightId().equals(insightId)).toList();
        }
        @Override public List<UserInsight> findInsightsByUser(UUID userId) {
            return insights.values().stream().filter(i -> i.userId().equals(userId)).toList();
        }
        @Override public void deleteInsight(UUID insightId) {
            insights.remove(insightId);
            evidence.removeIf(e -> e.insightId().equals(insightId));
        }
        @Override public void deleteAllForUser(UUID userId) {
            insights.values().removeIf(i -> i.userId().equals(userId));
        }
        @Override public long countEvidenceInGroup(UUID insightId, UUID groupId) {
            return evidence.stream().filter(e -> e.insightId().equals(insightId)
                    && groupId.equals(e.independenceGroupId())).count();
        }
    }
}
