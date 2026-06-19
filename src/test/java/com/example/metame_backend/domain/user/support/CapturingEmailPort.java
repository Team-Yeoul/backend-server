package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.EmailPort;

import java.util.ArrayList;
import java.util.List;

public class CapturingEmailPort implements EmailPort {

    private final List<String[]> sentEmails = new ArrayList<>();

    @Override
    public void sendPasswordResetEmail(String toEmail, String otpCode) {
        sentEmails.add(new String[]{toEmail, otpCode});
    }

    public boolean wasCalledWith(String email) {
        return sentEmails.stream().anyMatch(e -> e[0].equals(email));
    }

    public boolean wasCalled() {
        return !sentEmails.isEmpty();
    }
}
