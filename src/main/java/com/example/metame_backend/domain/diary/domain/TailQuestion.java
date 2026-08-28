package com.example.metame_backend.domain.diary.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class TailQuestion {

    private final UUID tailId;
    private final UUID parentQuestionId;
    private final String questionText;
    @With
    private final String userAnswer;
    private final LocalDateTime createdAt;
}
