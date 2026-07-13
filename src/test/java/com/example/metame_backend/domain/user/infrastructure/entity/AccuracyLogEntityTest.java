package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AccuracyLogEntity 단위 테스트")
class AccuracyLogEntityTest {

    private AccuracyLogEntity buildEntity() {
        return AccuracyLogEntity.builder()
                .logId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .accuracyPercent(java.math.BigDecimal.valueOf(45))
                .xpDelta(10.0)
                .maeDelta(5.0)
                .scoreBasis(ScoreBasis.RECORD_DEPTH)
                .build();
    }

    @Test
    @DisplayName("toDomain()은 모든 필드를 도메인 객체로 변환한다")
    void toDomain() {
        AccuracyLogEntity entity = buildEntity();

        AccuracyLog domain = entity.toDomain();

        assertThat(domain.getAccuracyPercent()).isEqualTo(java.math.BigDecimal.valueOf(45));
        assertThat(domain.getXpDelta()).isEqualTo(10.0);
        assertThat(domain.getMaeDelta()).isEqualTo(5.0);
        assertThat(domain.getScoreBasis()).isEqualTo(ScoreBasis.RECORD_DEPTH);
    }

    @Test
    @DisplayName("fromDomain()은 도메인 객체로부터 Entity를 생성한다")
    void fromDomain() {
        UUID userId = UUID.randomUUID();
        AccuracyLog domain = AccuracyLog.builder()
                .logId(UUID.randomUUID())
                .userId(userId)
                .accuracyPercent(java.math.BigDecimal.valueOf(80))
                .xpDelta(20.0)
                .maeDelta(3.0)
                .scoreBasis(ScoreBasis.BOTH)
                .build();

        AccuracyLogEntity entity = AccuracyLogEntity.fromDomain(domain);

        assertThat(entity.getAccuracyPercent()).isEqualTo(java.math.BigDecimal.valueOf(80));
        assertThat(entity.getUserId()).isEqualTo(userId);
        assertThat(entity.getScoreBasis()).isEqualTo(ScoreBasis.BOTH);
    }
}
