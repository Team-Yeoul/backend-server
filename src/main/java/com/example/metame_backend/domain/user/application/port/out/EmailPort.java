package com.example.metame_backend.domain.user.application.port.out;

public interface EmailPort {
    void sendPasswordResetEmail(String toEmail, String resetToken);
}
