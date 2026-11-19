package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;

import java.util.UUID;

public interface DailyRecordUseCase {

    DailyRecordDetailResponse createDailyRecord(UUID userId, CreateDailyRecordRequest request);

    /** 외부 AI 분석 결과(질문 문장, 메타인지 태그, 깊이 점수). DB에는 아무것도 쓰지 않는다. */
    record PreparedDailyRecord(java.time.LocalDate date, com.example.metame_backend.domain.diary.domain.QuestionType questionType,
                               String questionText, java.util.List<com.example.metame_backend.domain.metacognition.domain.MetacognitionTag> tags,
                               int depthScore) {
    }

    /** AI 분석만 수행한다. 트랜잭션 밖에서 호출해야 한다. */
    PreparedDailyRecord prepareDailyRecord(UUID userId, CreateDailyRecordRequest request);

    /** 분석 결과를 저장한다. 호출자의 트랜잭션에 참여한다(초안 발행 등 원자적 저장용). */
    DailyRecordDetailResponse saveDailyRecord(UUID userId, CreateDailyRecordRequest request, PreparedDailyRecord prepared);

    DailyRecordListResponse listDailyRecords(UUID userId, int page, int size, java.time.LocalDate startDate, java.time.LocalDate endDate);

    DailyRecordDetailResponse getDailyRecord(UUID userId, UUID recordId);

    DailyRecordDetailResponse updateDailyRecord(UUID userId, UUID recordId, UpdateDailyRecordRequest request);

    void deleteDailyRecord(UUID userId, UUID recordId);
}
