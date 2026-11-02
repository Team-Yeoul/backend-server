package com.example.metame_backend.domain.user.domain;

import com.example.metame_backend.domain.objective.domain.MonsterCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CogniKeywords 임시 표 검증")
class CogniKeywordsTest {

    @Test
    @DisplayName("표의 모든 몬스터 코드는 MonsterCode에 있는 값이다")
    void everyCodeIsKnown() {
        Set<String> known = Arrays.stream(MonsterCode.values()).map(Enum::name).collect(Collectors.toSet());

        CogniKeywords.TABLE.values().stream()
                .flatMap(java.util.List::stream)
                .forEach(code -> assertThat(known).contains(code));
    }

    @Test
    @DisplayName("58종 몬스터가 모두 최소 한 개의 단어와 연결되어 있다")
    void everyMonsterHasKeyword() {
        Set<String> linked = CogniKeywords.TABLE.values().stream()
                .flatMap(java.util.List::stream)
                .collect(Collectors.toSet());

        assertThat(linked).hasSize(MonsterCode.values().length);
    }

    @Test
    @DisplayName("표의 단어는 비어 있지 않다")
    void keywordsAreNotBlank() {
        assertThat(CogniKeywords.TABLE.keySet()).allSatisfy(keyword -> assertThat(keyword).isNotBlank());
    }
}
