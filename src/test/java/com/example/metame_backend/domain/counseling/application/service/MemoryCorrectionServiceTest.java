package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryCorrectionUseCase.InsightView;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserStatementKind;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemoryCorrectionServiceTest {

    @Mock MemoryStorePort store;
    MemoryCorrectionService service;

    final UUID userId = UUID.randomUUID();
    final UUID otherUser = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.now();

    @BeforeEach
    void setup() {
        service = new MemoryCorrectionService(store);
    }

    private UserInsight insight(UUID owner, InsightStatus status, LocalDateTime lastReinforced) {
        return new UserInsight(UUID.randomUUID(), owner, InsightType.PATTERN, "마감 직전에 몰아서 한다", 0.7, 0.5,
                status, "analysis-v1", now.minusDays(10), lastReinforced, now.minusDays(10), now.minusDays(10));
    }

    @Nested
    class Listing {

        @Test
        void supersededAndRetractedAreHiddenFromTheUser() {
            UserInsight active = insight(userId, InsightStatus.ACTIVE, now);
            UserInsight contested = insight(userId, InsightStatus.CONTESTED, now);
            given(store.findInsightsByUser(userId)).willReturn(List.of(
                    active, contested,
                    insight(userId, InsightStatus.SUPERSEDED, now),
                    insight(userId, InsightStatus.RETRACTED, now)));
            given(store.findEvidence(any())).willReturn(List.of());

            List<InsightView> views = service.listInsights(userId);

            assertThat(views).extracting(InsightView::status)
                    .containsExactlyInAnyOrder(InsightStatus.ACTIVE, InsightStatus.CONTESTED);
        }

        @Test
        void currentnessDecaysWithDaysSinceLastReinforcement() {
            UserInsight old = insight(userId, InsightStatus.ACTIVE, now.minusDays(3));
            given(store.findInsightsByUser(userId)).willReturn(List.of(old));
            given(store.findEvidence(old.insightId())).willReturn(List.of(org.mockito.Mockito.mock(InsightEvidence.class),
                    org.mockito.Mockito.mock(InsightEvidence.class)));

            InsightView view = service.listInsights(userId).get(0);

            // (1 + 3)^(-0.5) = 0.5
            assertThat(view.currentness()).isCloseTo(0.5, within(0.01));
            assertThat(view.evidenceCount()).isEqualTo(2);
        }
    }

    @Nested
    class Confirm {

        @Test
        void confirmRefreshesLastReinforcedTime() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now.minusDays(20));
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));
            given(store.saveInsight(any())).willAnswer(inv -> inv.getArgument(0));
            given(store.findEvidence(any())).willReturn(List.of());

            InsightView view = service.confirm(userId, mine.insightId());

            assertThat(view.lastReinforcedAt()).isAfter(now.minusDays(1));
            assertThat(view.currentness()).isCloseTo(1.0, within(0.01));
        }
    }

    @Nested
    class Correction {

        @Test
        void correctionSupersedesOldAndCreatesActiveReplacementWithNormalizedContent() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));
            given(store.saveInsight(any())).willAnswer(inv -> inv.getArgument(0));
            given(store.findEvidence(any())).willReturn(List.of());

            InsightView replacement = service.correct(userId, mine.insightId(), "  주말에 몰아서   한다 ");

            ArgumentCaptor<UserInsight> saved = ArgumentCaptor.forClass(UserInsight.class);
            verify(store, org.mockito.Mockito.times(2)).saveInsight(saved.capture());
            UserInsight superseded = saved.getAllValues().get(0);
            UserInsight created = saved.getAllValues().get(1);
            assertThat(superseded.insightId()).isEqualTo(mine.insightId());
            assertThat(superseded.status()).isEqualTo(InsightStatus.SUPERSEDED);
            assertThat(created.content()).isEqualTo("주말에 몰아서 한다");
            assertThat(created.status()).isEqualTo(InsightStatus.ACTIVE);
            assertThat(created.confidence()).isEqualTo(MemoryCorrectionService.CORRECTED_CONFIDENCE);
            assertThat(created.analysisVersion()).isEqualTo(MemoryCorrectionService.CORRECTION_VERSION);
            assertThat(replacement.content()).isEqualTo("주말에 몰아서 한다");
        }

        @Test
        void blankCorrectionIsRejectedBeforeAnyWrite() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));

            assertError(() -> service.correct(userId, mine.insightId(), "   "), ErrorCode.INVALID_REQUEST);
            verify(store, never()).saveInsight(any());
        }

        @Test
        void contentBoundaryAt4000AcceptedAnd4001Rejected() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));
            given(store.saveInsight(any())).willAnswer(inv -> inv.getArgument(0));
            given(store.findEvidence(any())).willReturn(List.of());

            service.correct(userId, mine.insightId(), "가".repeat(4000));
            assertError(() -> service.correct(userId, mine.insightId(), "가".repeat(4001)), ErrorCode.INVALID_REQUEST);
        }
    }

    @Nested
    class Ownership {

        @Test
        void otherUsersInsightLooksNotFoundForEveryAction() {
            UserInsight theirs = insight(otherUser, InsightStatus.ACTIVE, now);
            given(store.findInsightById(theirs.insightId())).willReturn(Optional.of(theirs));

            assertError(() -> service.confirm(userId, theirs.insightId()), ErrorCode.RESOURCE_NOT_FOUND);
            assertError(() -> service.correct(userId, theirs.insightId(), "x"), ErrorCode.RESOURCE_NOT_FOUND);
            assertError(() -> service.retract(userId, theirs.insightId()), ErrorCode.RESOURCE_NOT_FOUND);
            assertError(() -> service.delete(userId, theirs.insightId()), ErrorCode.RESOURCE_NOT_FOUND);
            verify(store, never()).deleteInsight(any());
            verify(store, never()).saveInsight(any());
        }

        @Test
        void unknownInsightIsNotFound() {
            UUID missing = UUID.randomUUID();
            given(store.findInsightById(missing)).willReturn(Optional.empty());

            assertError(() -> service.delete(userId, missing), ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    @Nested
    class RetractAndDelete {

        @Test
        void correctionRecordsExplicitCorrectionEvidenceOnTheReplacement() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));
            given(store.saveInsight(any())).willAnswer(inv -> inv.getArgument(0));
            given(store.findEvidence(any())).willReturn(List.of());

            service.correct(userId, mine.insightId(), "주말에 몰아서 한다");

            ArgumentCaptor<InsightEvidence> saved = ArgumentCaptor.forClass(InsightEvidence.class);
            verify(store, org.mockito.Mockito.atLeastOnce()).saveEvidence(saved.capture());
            assertThat(saved.getAllValues()).anySatisfy(e -> {
                assertThat(e.userStatementKind()).isEqualTo(UserStatementKind.EXPLICIT_CORRECTION);
                assertThat(e.polarity()).isEqualTo(EvidencePolarity.SUPPORT);
                assertThat(e.messageId()).isNull();
            });
        }

        @Test
        void confirmRecordsExplicitStatementEvidence() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));
            given(store.saveInsight(any())).willAnswer(inv -> inv.getArgument(0));

            service.confirm(userId, mine.insightId());

            ArgumentCaptor<InsightEvidence> saved = ArgumentCaptor.forClass(InsightEvidence.class);
            verify(store).saveEvidence(saved.capture());
            assertThat(saved.getValue().userStatementKind()).isEqualTo(UserStatementKind.EXPLICIT_STATEMENT);
            assertThat(saved.getValue().insightId()).isEqualTo(mine.insightId());
        }

        @Test
        void retractMarksRetractedWithoutDeletingTheRecord() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));

            service.retract(userId, mine.insightId());

            ArgumentCaptor<UserInsight> saved = ArgumentCaptor.forClass(UserInsight.class);
            verify(store).saveInsight(saved.capture());
            assertThat(saved.getValue().status()).isEqualTo(InsightStatus.RETRACTED);
            verify(store, never()).deleteInsight(any());
        }

        @Test
        void deleteRemovesInsightAndItsEvidence() {
            UserInsight mine = insight(userId, InsightStatus.ACTIVE, now);
            given(store.findInsightById(mine.insightId())).willReturn(Optional.of(mine));

            service.delete(userId, mine.insightId());

            verify(store).deleteInsight(mine.insightId());
        }

        @Test
        void accountDeletionDelegatesToStore() {
            service.deleteAllForUser(userId);

            verify(store).deleteAllForUser(userId);
        }
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }
}
