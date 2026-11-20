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
import org.springframework.transaction.annotation.Propagation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Clock;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DiaryDraftService {
    private final DiaryDraftRepositoryPort repository;
    private final DailyRecordUseCase dailyRecords;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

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

    /**
     * 임시 저장본을 정식 기록으로 발행한다.
     * 순서: (1) 읽기 검사 → (2) AI 분석(트랜잭션 밖) → (3) 짧은 트랜잭션에서 draft 행을 잠그고 revision을 다시 확인한 뒤
     * 기록 저장과 draft 삭제를 함께 커밋한다. 그래서 호출자는 발행이 커밋된 뒤에 DRAFT_CONFLICT를 받지 않는다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DailyRecordDetailResponse publish(UUID userId, long revision) {
        DiaryDraft draft = find(userId, false);
        if (draft.revision() != revision) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
        CreateDailyRecordRequest content = mapper.convertValue(draft.content(), CreateDailyRecordRequest.class);
        DailyRecordUseCase.PreparedDailyRecord prepared = dailyRecords.prepareDailyRecord(userId, content);

        return transactionTemplate.execute(status -> {
            DiaryDraft locked = find(userId, true);
            if (locked.revision() != revision) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
            DailyRecordDetailResponse result = dailyRecords.saveDailyRecord(userId, content, prepared);
            if (!repository.delete(userId, revision)) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
            return result;
        });
    }

    private DiaryDraft find(UUID userId, boolean lock) {
        return repository.find(userId, lock).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
