package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DiaryDraftRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DiaryDraft;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DiaryDraftService {
    private final DiaryDraftRepositoryPort repository;
    private final DailyRecordUseCase dailyRecords;
    private final ObjectMapper mapper;
    private final Clock clock;

    public DiaryDraft get(UUID userId) { return find(userId, false); }

    @Transactional
    public DiaryDraft save(UUID userId, CreateDailyRecordRequest content, long revision) {
        DiaryDraft draft = new DiaryDraft(userId, mapper.convertValue(content, new TypeReference<>() {}),
                Math.addExact(revision, 1), clock.instant());
        if (!repository.save(draft, revision)) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
        return draft;
    }

    @Transactional
    public void delete(UUID userId, long revision) {
        if (!repository.delete(userId, revision)) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
    }

    @Transactional
    public DailyRecordDetailResponse publish(UUID userId, long revision) {
        DiaryDraft draft = find(userId, true);
        if (draft.revision() != revision) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
        var result = dailyRecords.createDailyRecord(userId, mapper.convertValue(draft.content(), CreateDailyRecordRequest.class));
        delete(userId, revision);
        return result;
    }

    private DiaryDraft find(UUID userId, boolean lock) {
        return repository.find(userId, lock).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
