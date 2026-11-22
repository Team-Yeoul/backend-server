package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.global.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("온보딩 v3 10문항")
class OnboardingQuestionnaireTest {

    private static Map<String, Object> validAnswers() {
        Map<String, Object> answers = new HashMap<>();
        answers.put("1", "나는 생각이 많은 사람이다");
        answers.put("2", "꽤 아는 편이에요");
        answers.put("3", List.of("내가 뭘 좋아하고 잘하는지", "내 감정 패턴이 어떤지"));
        answers.put("4", List.of("시작하기가 어려워요"));
        answers.put("5", "친밀한 관계 친구처럼 대하듯이");
        answers.put("6", "같이 있으면 편하다");
        answers.put("7", "공감력");
        answers.put("8", List.of(1260, 420));
        answers.put("9", List.of("잠들기 전 조용할 때"));
        answers.put("10", "반복되는 패턴");
        return answers;
    }

    @Test
    @DisplayName("올바른 10문항 답변은 통과한다")
    void validAnswersPass() {
        OnboardingQuestionnaire.validate(validAnswers());
    }

    @Test
    @DisplayName("문항이 하나라도 빠지면 거부한다")
    void missingQuestionIsRejected() {
        Map<String, Object> answers = validAnswers();
        answers.remove("9");
        assertThatThrownBy(() -> OnboardingQuestionnaire.validate(answers)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("단일 선택에 선택지가 아닌 값이 오면 거부한다")
    void unknownChoiceIsRejected() {
        Map<String, Object> answers = validAnswers();
        answers.put("7", "눈치");
        assertThatThrownBy(() -> OnboardingQuestionnaire.validate(answers)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("혼자 있는 시간은 0~1439 사이 분 두 개여야 한다")
    void timeRangeBoundsAreChecked() {
        Map<String, Object> answers = validAnswers();
        answers.put("8", List.of(1440, 0));
        assertThatThrownBy(() -> OnboardingQuestionnaire.validate(answers)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("복수 선택은 최대 개수 3개(3번)를 넘기면 거부한다")
    void multiSelectLimitIsChecked() {
        Map<String, Object> answers = validAnswers();
        answers.put("3", List.of("내가 왜 자꾸 미루는지", "내가 뭘 좋아하고 잘하는지", "내 감정 패턴이 어떤지",
                "공부나 일을 더 잘하는 방법"));
        assertThatThrownBy(() -> OnboardingQuestionnaire.validate(answers)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("'잘 모르겠어요'나 빈 주관식은 한 문장 소개로 쓰지 않고 분석 텍스트에서도 뺀다")
    void unsureSentenceIsNotUsed() {
        Map<String, Object> answers = validAnswers();
        answers.put("1", "잘 모르겠어요");
        assertThat(OnboardingQuestionnaire.sentence(answers)).isNull();
    }

    @Test
    @DisplayName("5번 말투와 10번 피드백 방식을 상담 설정 값으로 바꾼다")
    void stylesAreMapped() {
        OnboardingStyle style = OnboardingQuestionnaire.style(validAnswers());
        assertThat(style.speechLevel()).isEqualTo("FRIENDLY_BANMAL");
        assertThat(style.feedbackStyle()).isEqualTo("FRANK");
    }
}
