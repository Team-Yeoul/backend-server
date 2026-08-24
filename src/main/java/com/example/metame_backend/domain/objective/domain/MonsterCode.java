package com.example.metame_backend.domain.objective.domain;

/**
 * mirror_monsters.monster_code — 백엔드에서 아는 몬스터 식별자의 닫힌 집합.
 * sources/Metame_기능명세서의 "몬스터 뱃지 도감"에는 영문 코드가 없어 의미 기반으로 직접 부여함.
 * 새 몬스터(STEP2 등)를 추가할 때는 이 enum에 값을 먼저 추가하고, sources/mirror_monsters_seed.sql과
 * OpenAIObjectiveAIClient/StubObjectiveAIClient의 태그 목록을 함께 갱신해야 한다.
 */
public enum MonsterCode {
    EXTERNAL_BLAME,          // 남탓 대마왕
    SELF_BLAME,              // 자책러
    OVERGENERALIZATION,      // 돋보기
    CATASTROPHIZING,         // 최악 시나리오 작가
    EMOTION_SURGE,           // 붐버
    EMOTION_SUPPRESSION,     // 억제자
    EMOTION_AVOIDANCE,       // 회피 기술자
    PROCRASTINATION,         // 미루기 견습생
    VALIDATION_SEEKING,      // 인정 구울
    SELF_PATTERN_AWARENESS   // 사륜안
}
