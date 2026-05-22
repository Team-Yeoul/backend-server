package com.example.metame_backend.global.dto;

public record MessageResponse(
        String message
) {
    public static MessageResponse of(String message) {
        return new MessageResponse(message);
    }

    public static MessageResponse success() {
        return new MessageResponse("Success");
    }
}
