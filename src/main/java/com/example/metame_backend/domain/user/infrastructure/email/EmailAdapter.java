package com.example.metame_backend.domain.user.infrastructure.email;

import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import jakarta.mail.internet.MimeMessage;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "metame.email.enabled", havingValue = "true")
public class EmailAdapter implements EmailPort {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Override
    public void sendPasswordResetEmail(String toEmail, String otpCode) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[MetaMe] 비밀번호 재설정 인증코드");
            helper.setText(buildEmailBody(otpCode), true);

            mailSender.send(message);
            log.info("Password reset OTP email sent to={}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to={}", toEmail, e);
            throw new RuntimeException("이메일 발송에 실패했습니다.", e);
        }
    }

    private String buildEmailBody(String otpCode) {
        return """
                <html>
                <body style="font-family: sans-serif; color: #333; max-width: 480px; margin: 0 auto;">
                  <h2 style="color: #1a1a1a;">비밀번호 재설정</h2>
                  <p>아래 6자리 인증코드를 앱에 입력해 비밀번호를 재설정하세요.</p>
                  <div style="background: #f5f5f5; border-radius: 8px; padding: 20px; text-align: center; margin: 24px 0;">
                    <span style="font-size: 36px; font-weight: bold; letter-spacing: 8px; color: #333;">%s</span>
                  </div>
                  <p style="color: #999; font-size: 13px;">
                    이 코드는 <strong>10분</strong> 후 만료됩니다.<br>
                    본인이 요청하지 않았다면 이 메일을 무시하세요.
                  </p>
                </body>
                </html>
                """.formatted(otpCode);
    }
}
