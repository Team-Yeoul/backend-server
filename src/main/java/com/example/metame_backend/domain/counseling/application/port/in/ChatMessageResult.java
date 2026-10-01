package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatMessage;

public record ChatMessageResult(ChatMessage message, String content) {}
