package com.example.metame_backend.global.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TimeZoneValidator 단위 테스트")
class TimeZoneValidatorTest {

    private final TimeZoneValidator validator = new TimeZoneValidator();

    @ParameterizedTest
    @ValueSource(strings = {"Asia/Seoul", "UTC", "America/New_York"})
    @DisplayName("유효한 IANA timezone이면 true를 반환한다")
    void validTimeZone_returnsTrue(String timezone) {
        assertThat(validator.isValid(timezone, mockContext())).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mars/Olympus", "Not A Timezone", "Asia/Nowhere"})
    @DisplayName("유효하지 않은 timezone이면 false를 반환한다")
    void invalidTimeZone_returnsFalse(String timezone) {
        assertThat(validator.isValid(timezone, mockContext())).isFalse();
    }

    private ConstraintValidatorContext mockContext() {
        return null; // 구현체가 context를 사용하지 않으므로 null로 충분
    }
}
