package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 온보딩 밸런스 게임(8문항). 순서와 내용이 고정이며, 질문 ID는 1부터 8까지 프론트 표시 순서와 같다.
 * <p>
 * 답변은 질문 ID(문자열 "1"~"8")를 키로 하는 객체로 받는다. 단일 선택은 문자열, 복수 선택은 문자열 배열이다.
 * "직접 입력"이 있는 질문은 선택지에 없는 자유 텍스트도 받는다.
 */
public final class BalanceGame {

    public enum Type { SINGLE, MULTI }

    public record Question(
            String id,
            String prompt,
            Type type,
            int maxSelect,
            List<String> options,
            boolean allowsCustom
    ) {
    }

    private static final int CUSTOM_MAX_LENGTH = 200;

    public static final List<Question> QUESTIONS = List.of(
            new Question("1", "내가 뭘 좋아하고 잘하는지, 얼마나 알고 있다고 느끼세요?", Type.SINGLE, 1,
                    List.of("거의 모르겠어요", "조금 알 것 같아요", "반반이에요", "꽤 알아요", "확실히 알아요"), false),
            new Question("2", "기록을 통해 가장 알고 싶은 나는 어떤 모습인가요?", Type.MULTI, 3,
                    List.of("내가 진짜 좋아하는 것", "내가 잘하는 것, 나의 강점", "에너지가 차오르는 순간과 빠지는 순간",
                            "감정이 움직이는 패턴", "자꾸 미루거나 멈추는 이유", "내가 중요하게 여기는 가치", "직접 입력"), true),
            new Question("3", "요즘 나에게서 자주 보이는 모습이 있나요?", Type.MULTI, Integer.MAX_VALUE,
                    List.of("남을 도울 때 힘이 나요", "혼자 깊이 파고들 때 즐거워요", "하고 싶은 게 많아 이것저것 시작해요",
                            "계획은 세우는데 실행이 어려워요", "기분에 따라 하루가 크게 달라져요", "잘 모르겠어요, 그걸 알고 싶어요", "직접 입력"), true),
            new Question("4", "메타미가 어떤 말투로 이야기하면 편하세요?", Type.SINGLE, 1,
                    List.of("정중한 존댓말", "편안한 존댓말", "친구 같은 반말", "군더더기 없이 담백하게"), false),
            new Question("5", "기록을 분석해 드릴 때, 어떤 방식이 와닿으세요?", Type.SINGLE, 1,
                    List.of("따뜻한 공감형", "솔직한 직언형", "근거 중심형", "질문형"), false),
            new Question("6", "최근 시간 가는 줄 몰랐던 순간이 있었나요?", Type.MULTI, Integer.MAX_VALUE,
                    List.of("무언가를 만들 때", "누군가와 깊이 대화할 때", "새로운 걸 배울 때", "정리하고 계획할 때",
                            "몸을 움직일 때", "잘 떠오르지 않아요", "직접 입력"), true),
            new Question("7", "언제 기록하는 게 가장 편하세요?", Type.MULTI, Integer.MAX_VALUE,
                    List.of("아침, 하루를 시작하며", "이동 중이나 쉬는 틈에", "자기 전, 하루를 돌아보며",
                            "마음이 움직였을 때 바로", "아직 모르겠어요"), false),
            new Question("8", "기록이 쌓이면 무엇을 가장 먼저 보고 싶나요?", Type.SINGLE, 1,
                    List.of("내가 좋아하는 것", "나의 강점", "반복되는 흐름", "생각한 나 vs 기록 속 나", "직접 입력"), true)
    );

    private BalanceGame() {
    }

    /**
     * 8문항이 모두 올바른 형식으로 답변되었는지 검사한다. 하나라도 어긋나면 VALIDATION_FAILED.
     */
    public static void validate(Map<String, Object> answers) {
        for (Question question : QUESTIONS) {
            if (!answers.containsKey(question.id())) {
                throw invalid("%s번 질문에 답해 주세요.".formatted(question.id()));
            }
        }
        for (String id : answers.keySet()) {
            if (QUESTIONS.stream().noneMatch(question -> question.id().equals(id))) {
                throw invalid("알 수 없는 질문 번호입니다: " + id);
            }
        }
        for (Question question : QUESTIONS) {
            validateOne(question, answers.get(question.id()));
        }
    }

    private static void validateOne(Question question, Object value) {
        if (question.type() == Type.SINGLE) {
            if (!(value instanceof String text)) {
                throw invalid("%s번 질문은 문자열 하나로 답해야 합니다.".formatted(question.id()));
            }
            checkChoice(question, text);
            return;
        }
        if (!(value instanceof Collection<?> values) || values.isEmpty()) {
            throw invalid("%s번 질문은 하나 이상 골라야 합니다.".formatted(question.id()));
        }
        if (values.size() > question.maxSelect()) {
            throw invalid("%s번 질문은 최대 %d개까지 고를 수 있습니다.".formatted(question.id(), question.maxSelect()));
        }
        for (Object item : values) {
            if (!(item instanceof String text)) {
                throw invalid("%s번 질문의 답변은 문자열이어야 합니다.".formatted(question.id()));
            }
            checkChoice(question, text);
        }
    }

    private static void checkChoice(Question question, String text) {
        if (question.options().contains(text)) {
            return;
        }
        boolean isCustom = question.allowsCustom() && !text.isBlank() && text.length() <= CUSTOM_MAX_LENGTH;
        if (!isCustom) {
            throw invalid("%s번 질문의 선택지가 올바르지 않습니다.".formatted(question.id()));
        }
    }

    /**
     * 분석 AI에 넘길 텍스트. 질문 문구와 골라진 답변을 질문 순서대로 적는다.
     */
    public static String toAnalysisText(Map<String, Object> answers) {
        return QUESTIONS.stream()
                .map(question -> question.prompt() + "\n답: " + answerText(answers.get(question.id())))
                .collect(Collectors.joining("\n"));
    }

    private static String answerText(Object value) {
        if (value instanceof Collection<?> values) {
            return values.stream().map(String::valueOf).collect(Collectors.joining(", "));
        }
        return String.valueOf(value);
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, message);
    }
}
