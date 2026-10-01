package com.example.metame_backend.domain.diary.domain;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DiaryDraft(UUID userId, Map<String, Object> content, long revision, Instant updatedAt) {}
