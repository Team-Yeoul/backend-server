package com.example.metame_backend.domain.user.infrastructure.email;

import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "metame.email.enabled", havingValue = "false", matchIfMissing = true)
public class StubEmailAdapter implements EmailPort {

    @Override
    public void sendPasswordResetEmail(String toEmail, String otpCode) {
        log.warn("[STUB] 이메일 미발송 — to={}, otp={}", toEmail, otpCode);
    }
}
