package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 온보딩 v3 질문 10문항. 답변 키는 화면 순서 "1"~"10"이다.
 * <p>
 * 값 형식: 주관식은 문자열(빈 문자열이면 건너뜀), 단일 선택은 문자열, 복수 선택은 문자열 배열,
 * 8번(혼자 있는 시간)은 [시작분, 끝분] 숫자 두 개(0~1439, 끝이 시작보다 작으면 자정을 넘김).
 */
public final class OnboardingQuestionnaire {

    public static final int QUESTION_COUNT = 10;

    /** 1번 주관식에서 "잘 모르겠어요"를 고른 경우의 값. 한 문장 소개로 쓰지 않는다. */
    public static final String UNSURE_SENTENCE = "잘 모르겠어요";

    private static final int TEXT_MAX_LENGTH = 200;
    private static final int MINUTES_PER_DAY = 1440;

    public enum Kind { TEXT, SINGLE, MULTI, TIME_RANGE }

    /** maxSelect: 복수 선택의 최대 개수(주관식·단일은 의미 없음). 4번·9번은 선택지 전부를 고를 수 있다. */
    public record Question(String key, String prompt, Kind kind, int maxSelect, List<String> options) {
    }

    private static final String TREAT_PACEMAKER = "페이스메이커가 되어 매우 높으신 분들을 대하듯이";
    private static final String TREAT_FRIEND = "친밀한 관계 친구처럼 대하듯이";
    private static final String TREAT_JUNIOR = "아랫사람을 대하듯이";
    private static final String TREAT_TEXTBOOK = "국어책 읽듯이";

    private static final String SEE_EMOTION_FLOW = "감정의 흐름";
    private static final String SEE_PATTERN = "반복되는 패턴";
    private static final String SEE_OTHERS_VIEW = "남이 보는 나";
    private static final String SEE_GROWTH = "성장 지표";

    public static final List<Question> QUESTIONS = List.of(
            new Question("1", "당신은 스스로를 한 문장으로 설명할 수 있나요?", Kind.TEXT, 0, List.of()),
            new Question("2", "평소에 스스로를 얼마나 잘 알고 있다고 느끼세요?", Kind.SINGLE, 1,
                    List.of("전혀 몰라요", "잘 모르는 편이에요", "보통이에요", "꽤 아는 편이에요", "잘 알아요")),
            new Question("3", "요즘 나에 대해 가장 알고 싶은 건 뭐예요?", Kind.MULTI, 3,
                    List.of("내가 왜 자꾸 미루는지", "내가 뭘 좋아하고 잘하는지", "내 감정 패턴이 어떤지",
                            "공부나 일을 더 잘하는 방법", "인간관계에서의 내 모습")),
            new Question("4", "요즘 반복되는 패턴이 있다면 어떤 쪽에 가까워요?", Kind.MULTI, 5,
                    List.of("계획은 세우는데 잘 안 지켜요", "시작하기가 어려워요", "감정에 따라 행동이 많이 바뀌어요",
                            "뭘 원하는지 잘 모르겠어요", "열심히는 하는데 방향이 헷갈려요")),
            new Question("5", "어떤 관계(태도)로 대하는 것이 편하신가요?", Kind.SINGLE, 1,
                    List.of(TREAT_PACEMAKER, TREAT_FRIEND, TREAT_JUNIOR, TREAT_TEXTBOOK)),
            new Question("6", "남한테 자주 듣는 말 하나를 골라주세요.", Kind.SINGLE, 1,
                    List.of("생각이 깊다", "같이 있으면 편하다", "추진력이 있다", "엉뚱하고 독특하다")),
            new Question("7", "내가 생각하는 내 장점 하나를 골라주세요.", Kind.SINGLE, 1,
                    List.of("공감력", "끈기", "분석력", "창의력")),
            new Question("8", "하루 중 혼자 있는 시간은 주로 언제인가요?", Kind.TIME_RANGE, 2, List.of()),
            new Question("9", "기록이 잘 써지는 순간은 언제인가요?", Kind.MULTI, 4,
                    List.of("잠들기 전 조용할 때", "감정이 크게 흔들린 직후", "일을 끝내고 정리할 때", "사람을 만나고 돌아온 뒤")),
            new Question("10", "기록이 쌓이면 무엇을 가장 먼저 보고 싶나요?", Kind.SINGLE, 1,
                    List.of(SEE_EMOTION_FLOW, SEE_PATTERN, SEE_OTHERS_VIEW, SEE_GROWTH))
    );

    private OnboardingQuestionnaire() {
    }

    /** 10문항이 모두 올바른 형식으로 답변되었는지 검사한다. 하나라도 어긋나면 VALIDATION_FAILED. */
    public static void validate(Map<String, Object> answers) {
        for (Question question : QUESTIONS) {
            if (!answers.containsKey(question.key())) {
                throw invalid("%s번 질문에 답해 주세요.".formatted(question.key()));
            }
        }
        for (String key : answers.keySet()) {
            if (QUESTIONS.stream().noneMatch(question -> question.key().equals(key))) {
                throw invalid("알 수 없는 질문 번호입니다: " + key);
            }
        }
        for (Question question : QUESTIONS) {
            validateOne(question, answers.get(question.key()));
        }
    }

    /** 분석 AI에 넘길 텍스트. 질문 문구와 답변을 질문 순서대로 적는다. 건너뛴 주관식은 뺀다. */
    public static String toAnalysisText(Map<String, Object> answers) {
        return QUESTIONS.stream()
                .filter(question -> !isSkipped(question, answers.get(question.key())))
                .map(question -> question.prompt() + "\n답: " + render(question, answers.get(question.key())))
                .collect(Collectors.joining("\n"));
    }

    /** 1번 주관식을 한 문장 소개로 쓴다. 건너뛰었거나 "잘 모르겠어요"면 null. */
    public static String sentence(Map<String, Object> answers) {
        Object value = answers.get("1");
        if (!(value instanceof String text) || text.isBlank() || UNSURE_SENTENCE.equals(text.strip())) {
            return null;
        }
        return text.strip();
    }

    /** 7번 장점 답변. 프로필의 강점 자리에 쓴다. */
    public static String selfStrength(Map<String, Object> answers) {
        return String.valueOf(answers.get("7"));
    }

    /** 6번 "남한테 듣는 말". 프로필의 타인 평가 자리에 쓴다. */
    public static String othersFeedback(Map<String, Object> answers) {
        return String.valueOf(answers.get("6"));
    }

    /** 5번으로 상담 말투를, 10번으로 피드백 방식을 정한다. 선택지에 없는 값은 기본값을 쓴다. */
    public static OnboardingStyle style(Map<String, Object> answers) {
        String speech = switch (String.valueOf(answers.get("5"))) {
            case TREAT_PACEMAKER -> "POLITE_FORMAL";
            case TREAT_FRIEND -> "FRIENDLY_BANMAL";
            case TREAT_JUNIOR -> "POLITE_CASUAL";
            case TREAT_TEXTBOOK -> "PLAIN";
            default -> OnboardingStyle.DEFAULT_SPEECH_LEVEL;
        };
        String feedback = switch (String.valueOf(answers.get("10"))) {
            case SEE_EMOTION_FLOW -> "WARM_EMPATHY";
            case SEE_PATTERN -> "FRANK";
            case SEE_OTHERS_VIEW -> "QUESTION";
            case SEE_GROWTH -> "EVIDENCE_BASED";
            default -> OnboardingStyle.DEFAULT_FEEDBACK_STYLE;
        };
        return new OnboardingStyle(speech, feedback);
    }

    private static void validateOne(Question question, Object value) {
        switch (question.kind()) {
            case TEXT -> {
                if (!(value instanceof String text) || text.length() > TEXT_MAX_LENGTH) {
                    throw invalid("%s번 질문은 %d자 이하의 문자열로 답해 주세요.".formatted(question.key(), TEXT_MAX_LENGTH));
                }
            }
            case SINGLE -> {
                if (!(value instanceof String text) || !question.options().contains(text)) {
                    throw invalid("%s번 질문의 선택지가 올바르지 않습니다.".formatted(question.key()));
                }
            }
            case MULTI -> {
                if (!(value instanceof Collection<?> values) || values.isEmpty()) {
                    throw invalid("%s번 질문은 하나 이상 골라야 합니다.".formatted(question.key()));
                }
                if (values.size() > question.maxSelect() || new HashSet<>(values).size() != values.size()) {
                    throw invalid("%s번 질문의 선택이 올바르지 않습니다.".formatted(question.key()));
                }
                for (Object item : values) {
                    if (!(item instanceof String text) || !question.options().contains(text)) {
                        throw invalid("%s번 질문의 선택지가 올바르지 않습니다.".formatted(question.key()));
                    }
                }
            }
            case TIME_RANGE -> {
                if (!(value instanceof Collection<?> values) || values.size() != 2) {
                    throw invalid("%s번 질문은 시작과 끝 시각 두 개로 답해 주세요.".formatted(question.key()));
                }
                for (Object item : values) {
                    if (!(item instanceof Integer minute) || minute < 0 || minute >= MINUTES_PER_DAY) {
                        throw invalid("%s번 질문의 시각은 0~1439 사이 분 단위여야 합니다.".formatted(question.key()));
                    }
                }
            }
        }
    }

    private static boolean isSkipped(Question question, Object value) {
        return question.kind() == Kind.TEXT && (!(value instanceof String text) || text.isBlank());
    }

    private static String render(Question question, Object value) {
        return switch (question.kind()) {
            case TIME_RANGE -> {
                List<?> range = (List<?>) value;
                yield clock((Integer) range.get(0)) + "~" + clock((Integer) range.get(1));
            }
            case MULTI -> ((Collection<?>) value).stream().map(String::valueOf).collect(Collectors.joining(", "));
            default -> String.valueOf(value).strip();
        };
    }

    private static String clock(int minutes) {
        return "%02d:%02d".formatted(minutes / 60, minutes % 60);
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, message);
    }
}
