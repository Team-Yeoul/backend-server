package com.example.metame_backend.domain.user.infrastructure.email;

import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import jakarta.mail.internet.MimeMessage;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailAdapter implements EmailPort {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetToken) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[MetaMe] 비밀번호 재설정");
            helper.setText(buildEmailBody(resetToken), true);

            mailSender.send(message);
            log.info("Password reset email sent to={}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to={}", toEmail, e);
            throw new RuntimeException("이메일 발송에 실패했습니다.", e);
        }
    }

    private String buildEmailBody(String resetToken) {
        return """
                <html>
                <body style="font-family: sans-serif; color: #333;">
                  <h2>비밀번호 재설정</h2>
                  <p>아래 코드를 앱에 입력해 비밀번호를 재설정하세요.</p>
                  <p style="font-size: 24px; font-weight: bold; letter-spacing: 4px;">%s</p>
                  <p style="color: #999; font-size: 13px;">이 코드는 15분 후 만료됩니다.<br>본인이 요청하지 않았다면 이 메일을 무시하세요.</p>
                </body>
                </html>
                """.formatted(resetToken);
    }
}
