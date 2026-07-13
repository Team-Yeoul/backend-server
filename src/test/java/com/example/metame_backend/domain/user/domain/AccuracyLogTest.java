package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AccuracyLog 도메인 모델 테스트")
class AccuracyLogTest {

    @Nested
    @DisplayName("임계값 충족 여부 확인")
    class MeetsThresholdTest {

        @Test
        @DisplayName("정확도가 임계값 이상이면 true를 반환한다")
        void meetsThreshold_AboveThreshold_ReturnsTrue() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(85))
                    .xpDelta(10.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.meetsThreshold(80)).isTrue();
        }

        @Test
        @DisplayName("정확도가 임계값 미만이면 false를 반환한다")
        void meetsThreshold_BelowThreshold_ReturnsFalse() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(75))
                    .xpDelta(10.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.meetsThreshold(80)).isFalse();
        }
    }

    @Nested
    @DisplayName("별명 언락 조건 확인")
    class CanUnlockNicknameTest {

        @Test
        @DisplayName("정확도가 80% 이상이면 별명을 언락할 수 있다")
        void canUnlockNickname_Above80_ReturnsTrue() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(80))
                    .xpDelta(10.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.canUnlockNickname()).isTrue();
        }

        @Test
        @DisplayName("정확도가 80% 미만이면 별명을 언락할 수 없다")
        void canUnlockNickname_Below80_ReturnsFalse() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(79))
                    .xpDelta(10.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.canUnlockNickname()).isFalse();
        }
    }

    @Nested
    @DisplayName("양의 성장 여부 확인")
    class HasPositiveGrowthTest {

        @Test
        @DisplayName("XP 증가가 있으면 true를 반환한다")
        void hasPositiveGrowth_PositiveXp_ReturnsTrue() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(50))
                    .xpDelta(10.0)
                    .maeDelta(0.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.hasPositiveGrowth()).isTrue();
        }

        @Test
        @DisplayName("MAE 감소가 있으면 true를 반환한다")
        void hasPositiveGrowth_PositiveMae_ReturnsTrue() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(50))
                    .xpDelta(0.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.MAE_IMPROVE)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.hasPositiveGrowth()).isTrue();
        }

        @Test
        @DisplayName("XP와 MAE 모두 0이면 false를 반환한다")
        void hasPositiveGrowth_NoGrowth_ReturnsFalse() {
            // given
            AccuracyLog log = AccuracyLog.builder()
                    .logId(UUID.randomUUID())
                    .userId(UUID.randomUUID())
                    .accuracyPercent(java.math.BigDecimal.valueOf(50))
                    .xpDelta(0.0)
                    .maeDelta(0.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH)
                    .createdAt(LocalDateTime.now())
                    .build();

            // when & then
            assertThat(log.hasPositiveGrowth()).isFalse();
        }
    }
}
