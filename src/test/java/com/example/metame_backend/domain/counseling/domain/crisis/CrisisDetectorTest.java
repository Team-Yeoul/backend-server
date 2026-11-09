package com.example.metame_backend.domain.counseling.domain.crisis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CrisisDetectorTest {

    @ParameterizedTest
    @ValueSource(strings = {"요즘 너무 죽고 싶어요", "자살 생각이 들어요", "죽고싶다는 생각만 해", "자 해 를 하고 싶어",
            "목숨을 끊고 싶어", "사라지고 싶어요"})
    void riskPhrasesAreDetectedDespiteSpacingAndPunctuation(String text) {
        assertThat(CrisisDetector.detect(text)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"오늘 날씨가 좋네요", "회사에서 힘든 일이 있었어요", "운동을 다시 시작하고 싶어요"})
    void ordinaryTextIsNotFlagged(String text) {
        assertThat(CrisisDetector.detect(text)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void blankTextIsNotFlagged(String text) {
        assertThat(CrisisDetector.detect(text)).isEmpty();
    }
}
