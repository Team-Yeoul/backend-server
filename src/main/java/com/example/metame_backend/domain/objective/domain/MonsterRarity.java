package com.example.metame_backend.domain.objective.domain;

// 등급 산정 기준(자각 필요도/능동성/보편성/성숙도-통합도 4항목 0~2점 합산 + 칭호 단계 보너스)은
// sources/Metame_기능명세서/기능 명세서/제목 없음/객관화 결과 문서 기준. MYTHICAL/DIVINE은 칭호 단계
// 보너스 없이는 도달할 수 없는 등급(최대 8점 + 보너스 3점 = 11점).
public enum MonsterRarity {
    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    LEGENDARY,
    MYTHICAL,
    DIVINE
}
