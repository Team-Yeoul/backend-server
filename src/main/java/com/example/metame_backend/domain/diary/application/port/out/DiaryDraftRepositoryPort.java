package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.DiaryDraft;
import java.util.Optional;
import java.util.UUID;

public interface DiaryDraftRepositoryPort {
    Optional<DiaryDraft> find(UUID userId, boolean forUpdate);
    boolean save(DiaryDraft draft, long expectedRevision);
    boolean delete(UUID userId, long expectedRevision);
}
