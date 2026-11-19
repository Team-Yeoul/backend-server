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

    /**
     * 임시 저장본을 정식 기록으로 발행한다.
     * 기록 생성은 AI 호출을 포함하므로 draft 행 잠금을 잡은 트랜잭션 안에서 실행하지 않는다.
     * 기록이 생성된 뒤 draft를 revision 조건부로 지운다. 그 사이 draft가 바뀌었으면 DRAFT_CONFLICT를 준다(기록은 이미 생성된 상태).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DailyRecordDetailResponse publish(UUID userId, long revision) {
        DiaryDraft draft = find(userId, false);
        if (draft.revision() != revision) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
        var result = dailyRecords.createDailyRecord(userId, mapper.convertValue(draft.content(), CreateDailyRecordRequest.class));
        if (!repository.delete(userId, revision)) throw new BusinessException(ErrorCode.DRAFT_CONFLICT);
        return result;
    }

    private DiaryDraft find(UUID userId, boolean lock) {
        return repository.find(userId, lock).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
