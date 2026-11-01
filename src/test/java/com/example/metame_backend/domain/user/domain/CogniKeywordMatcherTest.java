package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CogniKeywordMatcher 단위 테스트")
class CogniKeywordMatcherTest {

    private static final Map<String, List<String>> TABLE = Map.of(
            "미뤄", List.of("PROCRASTINATION"),
            "시작이 어려", List.of("PROCRASTINATION", "OVERTHINKING"),
            "불안", List.of("CATASTROPHIZING"));

    @Nested
    @DisplayName("점수와 근거")
    class CountsAndReasons {

        @Test
        @DisplayName("단어가 나온 횟수만큼 몬스터 점수를 센다")
        void countsOccurrences() {
            CogniKeywordMatcher.Match match = CogniKeywordMatcher.match("미뤄서 미뤄 버렸다", TABLE);

            assertThat(match.counts()).containsEntry("PROCRASTINATION", 2);
            assertThat(match.reasons().get("PROCRASTINATION")).containsExactly("미뤄");
        }

        @Test
        @DisplayName("한 단어가 여러 몬스터와 연결되면 모두 점수를 준다")
        void oneKeywordManyCodes() {
            // "미뤘다"에는 "미뤄"가 없으므로 "시작이 어려" 한 번만 맞는다
            CogniKeywordMatcher.Match match = CogniKeywordMatcher.match("시작이 어려워서 미뤘다", TABLE);

            assertThat(match.counts()).containsEntry("PROCRASTINATION", 1)
                    .containsEntry("OVERTHINKING", 1);
        }

        @Test
        @DisplayName("여러 단어가 같은 몬스터를 가리키면 점수를 합치고 근거도 모두 남긴다")
        void severalKeywordsSameCode() {
            CogniKeywordMatcher.Match match = CogniKeywordMatcher.match("시작이 어려워 미뤄", TABLE);

            assertThat(match.counts()).containsEntry("PROCRASTINATION", 2);
            assertThat(match.reasons().get("PROCRASTINATION")).containsExactlyInAnyOrder("미뤄", "시작이 어려");
        }

        @Test
        @DisplayName("매칭이 없으면 빈 결과다")
        void noMatch_isEmpty() {
            CogniKeywordMatcher.Match match = CogniKeywordMatcher.match("오늘은 날씨가 좋았다", TABLE);

            assertThat(match.isEmpty()).isTrue();
            assertThat(match.reasons()).isEmpty();
        }
    }

    @Nested
    @DisplayName("입력 예외 값")
    class EdgeInputs {

        @Test
        @DisplayName("빈 문자열과 null은 빈 결과다")
        void blankAndNull_empty() {
            assertThat(CogniKeywordMatcher.match("", TABLE).isEmpty()).isTrue();
            assertThat(CogniKeywordMatcher.match("   ", TABLE).isEmpty()).isTrue();
            assertThat(CogniKeywordMatcher.match(null, TABLE).isEmpty()).isTrue();
        }

        @Test
        @DisplayName("빈 표는 아무 것도 찾지 않는다")
        void emptyTable_empty() {
            assertThat(CogniKeywordMatcher.match("미뤄서 불안하다", Map.of()).isEmpty()).isTrue();
        }

        @Test
        @DisplayName("빈 단어는 무시한다")
        void blankKeyword_ignored() {
            Map<String, List<String>> table = Map.of("", List.of("PROCRASTINATION"));

            assertThat(CogniKeywordMatcher.match("미뤄", table).isEmpty()).isTrue();
        }

        @Test
        @DisplayName("공백이 달라도 단어 자체가 있으면 찾는다")
        void keywordInsideLongerText() {
            CogniKeywordMatcher.Match match = CogniKeywordMatcher.match("요즘 불안해서 잠을 못 잔다", TABLE);

            assertThat(match.counts()).containsEntry("CATASTROPHIZING", 1);
        }
    }
}
