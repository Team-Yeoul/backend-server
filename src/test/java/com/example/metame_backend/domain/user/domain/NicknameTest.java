package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Nickname 도메인 모델 테스트")
class NicknameTest {

    private Nickname build(NicknameType type) {
        return Nickname.builder()
                .nicknameId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .nicknameType(type)
                .monsterId(UUID.randomUUID())
                .reason("테스트이유")
                .createdBy(type == NicknameType.AI ? null : UUID.randomUUID())
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("AI 타입이면 isAiGenerated()가 true를 반환한다")
    void isAiGenerated_true() {
        assertThat(build(NicknameType.AI).isAiGenerated()).isTrue();
    }

    @Test
    @DisplayName("SELF/OTHERS 타입이면 isAiGenerated()가 false를 반환한다")
    void isAiGenerated_false() {
        assertThat(build(NicknameType.SELF).isAiGenerated()).isFalse();
        assertThat(build(NicknameType.OTHERS).isAiGenerated()).isFalse();
    }

    @Test
    @DisplayName("SELF 타입이면 isSelfAssigned()가 true를 반환한다")
    void isSelfAssigned_true() {
        assertThat(build(NicknameType.SELF).isSelfAssigned()).isTrue();
    }

    @Test
    @DisplayName("OTHERS 타입이면 isFromOthers()가 true를 반환한다")
    void isFromOthers_true() {
        assertThat(build(NicknameType.OTHERS).isFromOthers()).isTrue();
    }

    @Test
    @DisplayName("세 타입은 서로 배타적이다")
    void typesAreMutuallyExclusive() {
        Nickname ai = build(NicknameType.AI);
        assertThat(ai.isAiGenerated()).isTrue();
        assertThat(ai.isSelfAssigned()).isFalse();
        assertThat(ai.isFromOthers()).isFalse();

        Nickname self = build(NicknameType.SELF);
        assertThat(self.isSelfAssigned()).isTrue();
        assertThat(self.isAiGenerated()).isFalse();
        assertThat(self.isFromOthers()).isFalse();

        Nickname others = build(NicknameType.OTHERS);
        assertThat(others.isFromOthers()).isTrue();
        assertThat(others.isAiGenerated()).isFalse();
        assertThat(others.isSelfAssigned()).isFalse();
    }

    @Nested
    @DisplayName("NicknameType 생성 정책")
    class CreationPolicy {

        @Test
        @DisplayName("AI 타입은 API를 통해 수동 생성할 수 없다")
        void ai_isNotManuallyCreatable() {
            assertThat(NicknameType.AI.isManuallyCreatable()).isFalse();
        }

        @Test
        @DisplayName("SELF, OTHERS 타입은 API를 통해 수동 생성할 수 있다")
        void selfAndOthers_areManuallyCreatable() {
            assertThat(NicknameType.SELF.isManuallyCreatable()).isTrue();
            assertThat(NicknameType.OTHERS.isManuallyCreatable()).isTrue();
        }

        @Test
        @DisplayName("SELF 타입은 본인 생성을 요구한다")
        void self_requiresSelfCreation() {
            assertThat(NicknameType.SELF.requiresSelfCreation()).isTrue();
        }

        @Test
        @DisplayName("AI, OTHERS 타입은 본인 생성을 요구하지 않는다")
        void aiAndOthers_doNotRequireSelfCreation() {
            assertThat(NicknameType.AI.requiresSelfCreation()).isFalse();
            assertThat(NicknameType.OTHERS.requiresSelfCreation()).isFalse();
        }
    }
}
