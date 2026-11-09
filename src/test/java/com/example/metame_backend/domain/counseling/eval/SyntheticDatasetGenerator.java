package com.example.metame_backend.domain.counseling.eval;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 합성 평가 데이터 생성기 (명세 §88). 실데이터가 없어 템플릿으로 만든다.
 *
 * 정답은 생성할 때 심어 둔 구조다(주제, 별칭 병합, 하위 흐름 분리, 브랜치 관계, 배치 경계).
 * 발화 문장은 템플릿이라 실제 언어의 다양성을 재현하지 않는다. 파이프라인의 구조 동작을 확인하는 용도다.
 * 같은 seed면 항상 같은 데이터가 나온다.
 */
public final class SyntheticDatasetGenerator {

    public static final int SESSIONS = 30;
    public static final int MESSAGES_PER_SESSION = 67;
    public static final long SEED = 20261109L;

    /** 주제 12개. 각 주제에 흐름 템플릿이 있다. */
    public static final List<String> TOPICS = List.of("운동", "수면", "회사", "가족", "돈", "여행",
            "식단", "친구", "공부", "취미", "건강", "이사");

    /** 병합 대상 별칭 4개: 별칭 → 정식 주제. 별칭이 나오면 정식 주제와 같은 주제로 봐야 한다. */
    public static final Map<String, String> ALIASES = Map.of(
            "잠", "수면", "헬스", "운동", "돈 관리", "돈", "가족 모임", "가족");

    /** 하위 흐름 분리 3개: 주제 → 흐름 두 개. 이 흐름은 서로 뚜렷이 달라야 한다. */
    public static final Map<String, List<String>> REFINEMENTS = Map.of(
            "운동", List.of("달리기", "웨이트"),
            "회사", List.of("업무 스트레스", "동료 관계"),
            "가족", List.of("부모님 연락", "형제 관계"));

    private static final Map<String, String[]> TEMPLATES = new LinkedHashMap<>();
    static {
        TEMPLATES.put("운동", new String[]{"요즘 운동을 자주 못 하고 있어요", "아침에 조금이라도 움직이고 싶어요",
                "운동하고 나면 기분이 좋아져요", "몸을 쓰는 게 잘 안 돼요"});
        TEMPLATES.put("수면", new String[]{"밤에 잠이 잘 안 와요", "새벽에 자꾸 깨요", "잠자리에 드는 시간이 늦어요"});
        TEMPLATES.put("회사", new String[]{"회사 일이 버거워요", "마감이 계속 밀려요", "팀원과 말이 잘 안 통해요"});
        TEMPLATES.put("가족", new String[]{"가족과 대화가 어색해요", "부모님 생각이 자주 나요", "집에 가는 게 부담스러워요"});
        TEMPLATES.put("돈", new String[]{"돈 쓰는 게 자꾸 걱정돼요", "월급을 모으기 어려워요", "충동 구매를 후회해요"});
        TEMPLATES.put("여행", new String[]{"다음 여행을 계획하고 싶어요", "혼자 떠나보고 싶어요"});
        TEMPLATES.put("식단", new String[]{"야식을 끊기 어려워요", "식사를 규칙적으로 하고 싶어요"});
        TEMPLATES.put("친구", new String[]{"친구에게 먼저 연락하기 어려워요", "오랜만에 친구를 만나고 싶어요"});
        TEMPLATES.put("공부", new String[]{"공부 계획이 자꾸 밀려요", "집중이 잘 안 돼요"});
        TEMPLATES.put("취미", new String[]{"요즘 사진 찍는 게 즐거워요", "새로운 취미를 찾고 싶어요"});
        TEMPLATES.put("건강", new String[]{"건강검진 결과가 걱정돼요", "피곤함이 계속돼요"});
        TEMPLATES.put("이사", new String[]{"이사를 고민하고 있어요", "동네가 마음에 안 들어요"});
    }

    private static final String[] RUN_TEMPLATES = {"달리기를 아침마다 해요", "러닝 코스를 바꿔 봤어요"};
    private static final String[] LIFT_TEMPLATES = {"헬스장에서 웨이트를 해요", "근력 운동을 늘리고 싶어요"};
    private static final String[] WORK_STRESS = {"업무 압박이 너무 커요", "마감 때문에 밤늦게까지 일해요"};
    private static final String[] COLLEAGUE = {"동료와 관계가 불편해요", "팀에서 소외된 느낌이 들어요"};
    private static final String[] PARENTS = {"부모님께 자주 연락드려요", "부모님 안부가 걱정돼요"};
    private static final String[] SIBLING = {"형제와 대화가 줄었어요", "동생과 거리감이 느껴져요"};

    private SyntheticDatasetGenerator() {}

    /** 세션 하나의 메시지와 정답. */
    public record Message(int index, String role, String content, LocalDateTime createdAt, String branch, String topic,
                          String refinedFlow, String alias) {}

    public record Session(int number, List<Message> messages, List<String> branches) {}

    public static List<Session> generate() {
        Random random = new Random(SEED);
        List<Session> sessions = new ArrayList<>();
        for (int s = 0; s < SESSIONS; s++) {
            sessions.add(session(s, random));
        }
        return sessions;
    }

    static Session session(int number, Random random) {
        LocalDateTime time = LocalDateTime.of(2026, 10, 1, 9, 0).plusDays(number);
        List<Message> out = new ArrayList<>();
        List<String> branches = List.of("main", "branch-" + (number % 3));
        for (int i = 0; i < MESSAGES_PER_SESSION; i++) {
            String branch = (i > MESSAGES_PER_SESSION / 2 && number % 3 == 0) ? branches.get(1) : branches.get(0);
            // 사용자 발화와 상담 파트너 발화를 번갈아 둔다
            boolean user = i % 2 == 0;
            String topic = TOPICS.get(random.nextInt(TOPICS.size()));
            String alias = null;
            String flow = null;
            String content;
            if (user) {
                if (random.nextInt(9) == 0) {
                    alias = ALIASES.keySet().stream().skip(random.nextInt(ALIASES.size())).findFirst().orElseThrow();
                    topic = ALIASES.get(alias);
                    content = "요즘 " + alias + " 얘기를 자주 하게 돼요";
                } else if (REFINEMENTS.containsKey(topic) && random.nextInt(3) == 0) {
                    flow = REFINEMENTS.get(topic).get(random.nextInt(2));
                    content = refinedSentence(topic, flow, random);
                } else {
                    String[] options = TEMPLATES.get(topic);
                    content = options[random.nextInt(options.length)];
                }
            } else {
                content = "그렇군요. 조금 더 이야기해 주실래요?";
                topic = null;
            }
            time = time.plusMinutes(1 + random.nextInt(20));
            out.add(new Message(i, user ? "USER" : "ASSISTANT", content, time, branch, topic, flow, alias));
        }
        return new Session(number, out, branches);
    }

    private static String refinedSentence(String topic, String flow, Random random) {
        String[] pool = switch (flow) {
            case "달리기" -> RUN_TEMPLATES;
            case "웨이트" -> LIFT_TEMPLATES;
            case "업무 스트레스" -> WORK_STRESS;
            case "동료 관계" -> COLLEAGUE;
            case "부모님 연락" -> PARENTS;
            case "형제 관계" -> SIBLING;
            default -> new String[]{topic + " 이야기"};
        };
        return pool[random.nextInt(pool.length)];
    }
}
