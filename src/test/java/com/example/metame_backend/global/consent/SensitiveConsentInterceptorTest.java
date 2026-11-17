package com.example.metame_backend.global.consent;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

@DisplayName("SensitiveConsentInterceptor 단위 테스트")
class SensitiveConsentInterceptorTest {

    private final UUID userId = UUID.randomUUID();
    private ConsentUseCase consentUseCase;
    private SensitiveConsentInterceptor interceptor;

    @BeforeEach
    void setUp() {
        consentUseCase = mock(ConsentUseCase.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<ConsentUseCase> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(consentUseCase);
        interceptor = new SensitiveConsentInterceptor(provider);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CustomUserDetails(userId, "USER"), null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private HandlerMethod handler(String methodName) throws NoSuchMethodException {
        Method method = Gated.class.getMethod(methodName);
        return new HandlerMethod(new Gated(), method);
    }

    private HandlerMethod ungatedHandler() throws NoSuchMethodException {
        return new HandlerMethod(new Ungated(), Ungated.class.getMethod("anyMethod"));
    }

    private boolean invoke(String httpMethod, HandlerMethod handler) {
        return interceptor.preHandle(new MockHttpServletRequest(httpMethod, "/x"), new MockHttpServletResponse(), handler);
    }

    @Nested
    @DisplayName("쓰기 요청")
    class Writes {

        @Test
        @DisplayName("POST는 민감정보 동의를 확인한다")
        void postChecksConsent() throws Exception {
            assertThat(invoke("POST", handler("gatedMethod"))).isTrue();

            verify(consentUseCase).requireSensitiveConsent(userId);
        }

        @Test
        @DisplayName("동의가 없으면 예외를 던져 요청을 막는다")
        void rejectsWhenConsentMissing() throws Exception {
            doThrow(new BusinessException(ErrorCode.SENSITIVE_CONSENT_REQUIRED))
                    .when(consentUseCase).requireSensitiveConsent(any(UUID.class));

            assertThatThrownBy(() -> invoke("PATCH", handler("gatedMethod")))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENSITIVE_CONSENT_REQUIRED));
        }
    }

    @Nested
    @DisplayName("검사하지 않는 요청")
    class Skipped {

        @Test
        @DisplayName("GET과 DELETE는 철회 후에도 허용한다")
        void getAndDeleteAreNotChecked() throws Exception {
            assertThat(invoke("GET", handler("gatedMethod"))).isTrue();
            assertThat(invoke("DELETE", handler("gatedMethod"))).isTrue();

            verify(consentUseCase, never()).requireSensitiveConsent(any(UUID.class));
        }

        @Test
        @DisplayName("애노테이션이 없는 핸들러는 검사하지 않는다")
        void ungatedHandlerIsNotChecked() throws Exception {
            assertThat(invoke("POST", ungatedHandler())).isTrue();

            verify(consentUseCase, never()).requireSensitiveConsent(any(UUID.class));
        }
    }

    @SensitiveConsentRequired
    static class Gated {
        public void gatedMethod() {
        }
    }

    static class Ungated {
        public void anyMethod() {
        }
    }
}
