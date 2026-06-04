package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailQuestionAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;

import java.util.UUID;

public interface DailyQuestionUseCase {

    TodayQuestionResponse getTodayQuestion(UUID userId);

    TailQuestionResponse createTailQuestion(UUID userId, UUID questionId);

    TailQuestionResponse updateTailQuestionAnswer(UUID userId, UUID questionId, UUID tailId,
                                                   UpdateTailQuestionAnswerRequest request);
}
