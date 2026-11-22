package com.example.metame_backend.global.consent;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * {@link SensitiveConsentRequired}가 붙은 쓰기 요청에서 민감정보 동의를 확인한다.
 * 동의 유스케이스를 찾지 못하면 요청을 막는다(fail-closed).
 */
public class SensitiveConsentInterceptor implements HandlerInterceptor {

    private final ObjectProvider<ConsentUseCase> consentUseCase;

    public SensitiveConsentInterceptor(ObjectProvider<ConsentUseCase> consentUseCase) {
        this.consentUseCase = consentUseCase;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod) || !isGated(handlerMethod)) {
            return true;
        }
        if ("DELETE".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if ("GET".equalsIgnoreCase(request.getMethod()) && !readsGated(handlerMethod)) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // 인증되지 않은 요청은 보안 필터에서 이미 막혔다. 여기서는 인증된 사용자만 검사한다.
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            return true;
        }
        consentUseCase.getObject().requireSensitiveConsent(userDetails.getUserId());
        return true;
    }

    // AI를 호출하는 조회(메서드에 reads = true)만 GET을 검사한다
    private boolean readsGated(HandlerMethod handlerMethod) {
        SensitiveConsentRequired annotation = handlerMethod.getMethodAnnotation(SensitiveConsentRequired.class);
        return annotation != null && annotation.reads();
    }

    private boolean isGated(HandlerMethod handlerMethod) {
        return handlerMethod.hasMethodAnnotation(SensitiveConsentRequired.class)
                || AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), SensitiveConsentRequired.class) != null;
    }
}
