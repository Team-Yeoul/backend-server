package com.example.metame_backend.domain.diary.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MetacogBetting 도메인 테스트")
class MetacogBettingTest {

    private MetacogBetting newBetting() {
        return MetacogBetting.builder()
                .bettingId(UUID.randomUUID())
                .triggerId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .bettingCoin(100)
                .build();
    }

    @Test
    @DisplayName("새 베팅은 정산되지 않은 상태다")
    void newBettingIsNotSettled() {
        assertThat(newBetting().isSettled()).isFalse();
    }

    @Test
    @DisplayName("결과가 한 번 기록되면 정산된 상태가 된다")
    void submitResultSettles() {
        MetacogBetting settled = newBetting().submitResult(5.0, false, 150);

        assertThat(settled.isSettled()).isTrue();
        assertThat(settled.getRewardCoin()).isEqualTo(150);
    }

    @Test
    @DisplayName("이미 정산된 베팅에 다시 결과를 기록하면 예외가 발생해 보상이 중복 지급되지 않는다")
    void submitResultTwice_isRejected() {
        MetacogBetting settled = newBetting().submitResult(5.0, false, 150);

        assertThatThrownBy(() -> settled.submitResult(1.0, false, 200))
                .isInstanceOf(IllegalStateException.class);
    }
}
