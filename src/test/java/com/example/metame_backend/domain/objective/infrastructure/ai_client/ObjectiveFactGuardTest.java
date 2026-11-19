package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ObjectiveFactGuard 단위 테스트")
class ObjectiveFactGuardTest {

    private static final String ORIGINAL = "팀장이 또 내 보고서를 무시했다. 오늘 PPT를 3시간 동안 고쳤는데 두 번이나 반려됐다.";

    @Test
    @DisplayName("원문의 숫자·수량·영문 표현만 쓴 3인칭 관찰 문장은 통과한다")
    void validObservationPasses() {
        String fact = "사용자는 PPT를 3시간 동안 수정했고, 보고서가 2번 반려된 뒤 팀장이 검토하지 않았다고 느꼈습니다.";
        assertThat(ObjectiveFactGuard.violation(ORIGINAL, fact)).isEmpty();
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "사용자는 보고서를 세 번째로 반려당했습니다.|unknown_number",
            "사용자는 보고서를 5시간 동안 고쳤습니다.|unknown_number",
            "사용자는 2026년 보고서를 고쳤습니다.|unknown_number",
            "사용자는 Excel 보고서를 고쳤습니다.|unknown_latin_token",
            "팀장은 \"다시 해 와\"라고 말했습니다.|unknown_quote",
            "나는 보고서를 고쳤습니다.|first_person",
            "사용자는 번아웃입니다.|diagnosis",
            "사용자는 과한 반응을 보였습니다.|judgmental",
            "사용자는 어제 보고서를 고쳤습니다.|unknown_time",
            "사용자는 주말 내내 보고서를 고쳤습니다.|unknown_time",
            "사용자는 지난 주 금요일에 보고서를 고쳤습니다.|unknown_time",
            "  |blank"
    })
    @DisplayName("원문에 없는 숫자·수량·영문·인용문과 명세 금지 표현을 잡는다")
    void detectsClearRisks(String fact, String reason) {
        assertThat(ObjectiveFactGuard.violation(ORIGINAL, fact)).contains(reason.strip());
    }

    @Test
    @DisplayName("600자를 넘으면 잡는다")
    void tooLong() {
        assertThat(ObjectiveFactGuard.violation(ORIGINAL, "가".repeat(601))).contains("too_long");
    }

    @Test
    @DisplayName("원문에 있는 진단명·인용문은 그대로 옮겨도 통과한다")
    void termsPresentInOriginalPass() {
        String original = "병원에서 우울증 진단을 받았다. 의사가 \"쉬어야 한다\"고 했다.";
        assertThat(ObjectiveFactGuard.violation(original, "사용자는 우울증 진단을 받았고 의사에게 \"쉬어야 한다\"는 말을 들었습니다."))
                .isEmpty();
    }

    @Test
    @DisplayName("'한 일'처럼 수량이 아닌 표현은 숫자로 보지 않는다")
    void nonCounterUsageIgnored() {
        assertThat(ObjectiveFactGuard.violation("오늘 정리를 했다.", "사용자는 오늘 한 일을 정리했습니다.")).isEmpty();
    }

    @Test
    @DisplayName("[한계] 원문에 없는 한글 장소·인물·상황(회의 중, 동료 앞에서)이 추가되면 감지하지 못한다")
    void addedHangulContextNotDetected() {
        assertThat(ObjectiveFactGuard.violation(ORIGINAL,
                "사용자는 회의 중 동료 앞에서 팀장이 보고서를 무시했다고 기록했습니다.")).isEmpty();
    }

    @Test
    @DisplayName("원문에 있는 시간 표현은 띄어쓰기가 달라도 그대로 옮길 수 있다")
    void timeExpressionsPresentInOriginalPass() {
        String original = "지난주 금요일 밤에 팀장이 내 보고서를 무시했다.";
        assertThat(ObjectiveFactGuard.violation(original, "사용자는 지난 주 금요일 밤에 팀장이 보고서를 무시했다고 기록했습니다."))
                .isEmpty();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            // '그제야/그제서야'는 '그때서야'라는 뜻이라 날짜가 아니다 (CodeRabbit #109)
            "그때서야 보고서 내용을 이해했다.|사용자는 그제야 보고서 내용을 이해했습니다.",
            "그제야 이해했다.|사용자는 그제야 이해했다고 기록했습니다.",
            "그제야 이해했다.|사용자는 그제서야 이해했다고 기록했습니다.",
            // 원문의 실제 날짜 표현은 조사가 붙어도 그대로 옮길 수 있다
            "그제 보고서를 작성했다.|사용자는 그제 보고서를 작성했다고 기록했습니다.",
            "그제도 작업했다.|사용자는 그제도 작업했다고 기록했습니다."
    })
    @DisplayName("날짜가 아닌 '그제야'는 시간 표현으로 보지 않고, 원문에 있는 시간 표현은 그대로 옮길 수 있다")
    void geujeyaIsNotADate(String original, String fact) {
        assertThat(ObjectiveFactGuard.violation(original, fact)).isEmpty();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            // '그저께'와 '그제'는 같은 날(이틀 전)이다 (CodeRabbit #109)
            "그저께 보고서를 작성했다.|사용자는 그제 보고서를 작성했습니다.",
            "그제 보고서를 작성했다.|사용자는 그저께 보고서를 작성했습니다.",
            "그저께도 작업했다.|사용자는 그제도 작업했다고 기록했습니다.",
            "그제는 쉬었다.|사용자는 그저께는 쉬었다고 기록했습니다."
    })
    @DisplayName("같은 날을 뜻하는 '그저께'와 '그제'는 서로 바꿔 써도 통과한다")
    void equivalentDateExpressionsPass(String original, String fact) {
        assertThat(ObjectiveFactGuard.violation(original, fact)).isEmpty();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "보고서를 작성했다.|사용자는 그제 보고서를 작성했다고 기록했습니다.",
            "작업했다.|사용자는 그제도 작업했다고 기록했습니다.",
            // 원문의 '그제야'는 날짜가 아니므로 '그제'라는 날짜를 덧붙이는 근거가 되지 않는다
            "그제야 이해했다.|사용자는 그제 보고서를 이해했다고 기록했습니다.",
            "그제야 이해했다.|사용자는 어제 이해했다고 기록했습니다.",
            "보고서를 작성했다.|사용자는 그저께 보고서를 작성했다고 기록했습니다.",
            "그제야 이해했다.|사용자는 그저께 이해했다고 기록했습니다.",
            "그저께 보고서를 작성했다.|사용자는 어제 보고서를 작성했다고 기록했습니다."
    })
    @DisplayName("원문에 없는 실제 날짜 표현(조사가 붙은 꼴 포함)을 덧붙이면 계속 잡는다")
    void addedRealDateIsRejected(String original, String fact) {
        assertThat(ObjectiveFactGuard.violation(original, fact)).contains("unknown_time");
    }

    @Test
    @DisplayName("실제 Objective Mirror Flow PASS 출력(가상 입력)은 검사를 통과한다 (원문의 3시간을 그대로 옮김)")
    void realFlowObservationPasses() {
        assertThat(ObjectiveFactGuard.violation(REAL_FLOW_INPUT, REAL_FLOW_OBSERVATION)).isEmpty();
    }

    // 실제 Flow(A34MVR82SN, 별칭 WVMYD4YU9M) 호출에 쓴 가상 입력과 PASS 응답의 objective_observation
    static final String REAL_FLOW_INPUT =
            "팀 회의에서 내 아이디어를 설명했는데 아무도 반응하지 않았다. 3시간 동안 그 장면만 계속 떠올랐고, 내가 뭔가 잘못 말한 것 같다.";
    static final String REAL_FLOW_OBSERVATION = "사용자는 팀 회의에서 자신의 아이디어를 설명했다. "
            + "그 이후 참석자들로부터 반응을 받지 못했다고 기록했다. 사용자는 이후 3시간 동안 그 장면을 떠올렸다고 표현했다. "
            + "사용자는 자신이 뭔가 잘못 말한 것 같다고 생각했다.";
}
