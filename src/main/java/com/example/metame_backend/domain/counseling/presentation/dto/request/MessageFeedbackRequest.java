package com.example.metame_backend.domain.counseling.presentation.dto.request;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MessageFeedbackRequest(
        @NotNull FeedbackRating rating,
        @Size(max = 20)
        List<FeedbackReason> reasonTags,
        @Size(max = 1000) String text
) {}
