package com.example.metame_backend.domain.user.infrastructure.email;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;

@DisplayName("StubEmailAdapter 단위 테스트")
class StubEmailAdapterTest {

    private final StubEmailAdapter adapter = new StubEmailAdapter();

    @Test
    @DisplayName("sendPasswordResetEmail()는 예외 없이 완료된다")
    void sendPasswordResetEmail_noException() {
        assertThatNoException()
                .isThrownBy(() -> adapter.sendPasswordResetEmail("test@example.com", "123456"));
    }
}
