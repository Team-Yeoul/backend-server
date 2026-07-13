package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;

import java.util.UUID;

public interface DailyQuestionUseCase {

    TodayQuestionResponse getTodayQuestion(UUID userId);

    TailQuestionResponse createTailQuestion(UUID userId, UUID questionId);

    TailQuestionResponse updateTailQuestionAnswer(UUID userId, UUID questionId, UUID tailId, UpdateTailAnswerRequest request);
}
