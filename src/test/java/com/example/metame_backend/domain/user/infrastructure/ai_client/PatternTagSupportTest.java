package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PatternTagSupport 단위 테스트")
class PatternTagSupportTest {

    private static final Map<String, String> CATALOG = Map.of(
            "SELF_BLAME", "자책", "EXTERNAL_BLAME", "남탓");

    @Test
    @DisplayName("detections에서 카탈로그 코드의 건만 태그와 이유를 읽는다")
    void parsesKnownDetections() {
        String raw = """
                {"detections": [
                  {"tag": "SELF_BLAME", "reason": "실수를 되새긴다고 했다"},
                  {"tag": "SLIME", "reason": "카탈로그에 없는 코드"},
                  {"tag": "EXTERNAL_BLAME", "reason": "  남 탓을 한다  "}
                ]}
                """;

        assertThat(PatternTagSupport.parse(raw, CATALOG)).containsExactly(
                new PatternDetection("SELF_BLAME", "실수를 되새긴다고 했다"),
                new PatternDetection("EXTERNAL_BLAME", "남 탓을 한다"));
    }

    @Test
    @DisplayName("같은 패턴이 여러 번 드러나면 건마다 따로 읽는다")
    void keepsEveryOccurrence() {
        String raw = "{\"detections\": [{\"tag\": \"SELF_BLAME\", \"reason\": \"a\"}, {\"tag\": \"SELF_BLAME\", \"reason\": \"b\"}]}";

        assertThat(PatternTagSupport.parse(raw, CATALOG)).hasSize(2);
    }

    @Test
    @DisplayName("코드펜스로 감싸진 응답도 파싱한다")
    void parsesCodeFencedResponse() {
        String raw = "```json\n{\"detections\": [{\"tag\": \"SELF_BLAME\", \"reason\": \"a\"}]}\n```";

        assertThat(PatternTagSupport.parse(raw, CATALOG)).containsExactly(new PatternDetection("SELF_BLAME", "a"));
    }

    @Test
    @DisplayName("detections 키가 없거나 빈 목록이면 빈 결과를 반환한다")
    void missingOrEmptyDetections_returnsEmpty() {
        assertThat(PatternTagSupport.parse("{\"other\": 1}", CATALOG)).isEmpty();
        assertThat(PatternTagSupport.parse("{\"detections\": []}", CATALOG)).isEmpty();
    }

    @Test
    @DisplayName("JSON이 아니면 EXTERNAL_LLM_FAILED 예외가 발생한다")
    void invalidJson_throwsException() {
        assertThatThrownBy(() -> PatternTagSupport.parse("패턴이 보입니다", CATALOG))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
    }
}
