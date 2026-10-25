package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BalanceGame 단위 테스트")
class BalanceGameTest {

    private static Map<String, Object> validAnswers() {
        Map<String, Object> answers = new HashMap<>();
        answers.put("1", "꽤 알아요");
        answers.put("2", List.of("감정이 움직이는 패턴"));
        answers.put("3", List.of("계획은 세우는데 실행이 어려워요"));
        answers.put("4", "편안한 존댓말");
        answers.put("5", "근거 중심형");
        answers.put("6", List.of("무언가를 만들 때"));
        answers.put("7", List.of("자기 전, 하루를 돌아보며"));
        answers.put("8", "나의 강점");
        return answers;
    }

    private static void assertInvalid(Map<String, Object> answers) {
        assertThatThrownBy(() -> BalanceGame.validate(answers))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    @Test
    @DisplayName("8문항이 모두 올바르면 통과한다")
    void validAnswers_pass() {
        BalanceGame.validate(validAnswers());
    }

    @Test
    @DisplayName("고정된 질문은 8개이고 번호는 1부터 8까지다")
    void questionsAreFixedEight() {
        assertThat(BalanceGame.QUESTIONS).hasSize(8);
        assertThat(BalanceGame.QUESTIONS).extracting(BalanceGame.Question::id)
                .containsExactly("1", "2", "3", "4", "5", "6", "7", "8");
    }

    @Nested
    @DisplayName("문항 누락과 번호")
    class Completeness {

        @Test
        @DisplayName("한 문항이라도 빠지면 VALIDATION_FAILED이다")
        void missingQuestion_fails() {
            Map<String, Object> answers = validAnswers();
            answers.remove("8");
            assertInvalid(answers);
        }

        @Test
        @DisplayName("없는 질문 번호가 있으면 VALIDATION_FAILED이다")
        void unknownQuestionId_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("9", "나의 강점");
            assertInvalid(answers);
        }

        @Test
        @DisplayName("빈 답변 객체이면 VALIDATION_FAILED이다")
        void emptyAnswers_fails() {
            assertInvalid(new HashMap<>());
        }
    }

    @Nested
    @DisplayName("단일 선택과 복수 선택")
    class Choices {

        @Test
        @DisplayName("단일 선택 문항에 선택지가 아닌 값이 오면 VALIDATION_FAILED이다")
        void singleChoice_notInOptions_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("1", "모르겠어요");
            assertInvalid(answers);
        }

        @Test
        @DisplayName("단일 선택 문항에 배열이 오면 VALIDATION_FAILED이다")
        void singleChoice_array_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("4", List.of("편안한 존댓말"));
            assertInvalid(answers);
        }

        @Test
        @DisplayName("'직접 입력'이 없는 단일 선택 문항에는 자유 텍스트를 받지 않는다")
        void noCustomOption_rejectsFreeText() {
            Map<String, Object> answers = validAnswers();
            answers.put("5", "내가 만든 말투");
            assertInvalid(answers);
        }

        @Test
        @DisplayName("복수 선택 문항이 최대 개수를 넘으면 VALIDATION_FAILED이다")
        void multiChoice_overMax_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("2", List.of("내가 진짜 좋아하는 것", "내가 잘하는 것, 나의 강점",
                    "감정이 움직이는 패턴", "자꾸 미루거나 멈추는 이유"));
            assertInvalid(answers);
        }

        @Test
        @DisplayName("복수 선택 문항이 비어 있으면 VALIDATION_FAILED이다")
        void multiChoice_empty_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("7", List.of());
            assertInvalid(answers);
        }

        @Test
        @DisplayName("'직접 입력'이 있는 문항은 자유 텍스트를 받는다")
        void customOption_acceptsFreeText() {
            Map<String, Object> answers = validAnswers();
            answers.put("2", List.of("직접 입력", "내 방식대로 쉬는 법"));
            BalanceGame.validate(answers);
        }

        @Test
        @DisplayName("자유 텍스트가 200자를 넘으면 VALIDATION_FAILED이다")
        void customOption_over200_fails() {
            Map<String, Object> answers = validAnswers();
            answers.put("8", "가".repeat(201));
            assertInvalid(answers);
        }
    }

    @Test
    @DisplayName("분석 텍스트는 질문 순서대로 질문 문구와 답을 적는다")
    void analysisText_inQuestionOrder() {
        String text = BalanceGame.toAnalysisText(validAnswers());

        assertThat(text.indexOf("얼마나 알고")).isLessThan(text.indexOf("가장 알고 싶은"));
        assertThat(text).contains("답: 계획은 세우는데 실행이 어려워요");
        assertThat(text).contains("답: 무언가를 만들 때");
    }
}
