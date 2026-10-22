package com.example.metame_backend.domain.objective.domain;

/**
 * mirror_monsters.monster_code — 백엔드에서 아는 몬스터 식별자의 닫힌 집합.
 * V25 시드(58종)와 1:1로 맞춘다. 새 몬스터를 추가할 때는 이 enum에 값을 먼저 추가하고
 * 마이그레이션 시드와 AI 분석 태그 목록(OpenAIObjectiveAIClient 등)을 함께 갱신해야 한다.
 */
public enum MonsterCode {
    EXTERNAL_BLAME, // 남탓 군주
    SELF_BLAME, // 자책러
    OVERGENERALIZATION, // 돋보기
    BLACK_AND_WHITE, // 흑백
    MIND_READING, // 관심법
    CATASTROPHIZING, // 최악 시나리오 작가
    COMPARISON, // 천칭
    HEAVY_PERFECTIONISM, // 헤비 완벽주의
    SELF_RATIONALIZATION, // 자기 합리화 장인
    INTERPRETER, // 해석가
    EMOTION_SURGE, // 붐버
    EMOTION_SUPPRESSION, // 억제자
    SEESAW, // 시소
    ANXIETY_DETECTOR, // 불안 탐지기
    ANGER_IGNITER, // 분노 점화자
    SENSITIVE_RADAR, // 예민 레이더
    EMOTION_AVOIDANCE, // 회피 기술자
    DEPRESSIVE_SINKING, // 우울 침잠자
    OVER_IMMERSION, // 과몰입러
    INFECTION, // 감염자
    PROCRASTINATION, // 미루기 견습생
    IMPULSE_EXECUTOR, // 충동 실행가
    OVER_PREPARER, // 과준비러
    ONE_SHOT_FOCUS, // 일타 집중러
    WANDERER, // 방황자
    ACTION_TAKER, // 행동가
    FREE_SPIRIT, // 자유인
    ONE_TASK_FIXATION, // 일심단편러
    MULTITASKER, // 멀티태스커
    SOCIAL_CUES_STRATEGIST, // 눈치 전략가
    TETO, // 테토
    POSSESSION, // 빙의자
    NO_BOUNDARIES, // 무경계
    VALIDATION_SEEKING, // 인정 구울
    PUSH_PULL, // 밀당러
    DEPENDENCY_PILOT, // 의존 파일럿
    INDEPENDENT, // 자립가
    BATTERY, // 배터리
    SELF_PATTERN_AWARENESS, // 사륜안
    REMINDER, // 리마인더
    EFFORT_MAKER, // 노력가
    ANALYST, // 분석가
    BALANCE_GOLEM, // 균형 골렘
    FEEDBACK_ABSORBER, // 피드잭 흡수러
    METACOGNITION_ANGEL, // 메타인지 엔젤
    HEALER, // 힐러
    NAMER, // 명명자
    INNER_SAGE, // 내면 현자
    MOOD_DEPENDENT, // 기분파
    TENSION_PRONE, // 긴장러
    NOCTURNAL_INTELLECTUAL, // 야행성 지성자
    FATIGUE_VULNERABLE, // 피로 약자
    ENVIRONMENT_SYNC, // 환경 동기화
    TIME_HORROR, // 시간 호러
    EXPLORATION_LEADER, // 탐사 리더
    STABILITY_MAGE, // 안정 마법사
    EACH_WOOD, // 각목
    SLIME; // 슬라임
}
