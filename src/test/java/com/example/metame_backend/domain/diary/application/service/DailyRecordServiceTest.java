package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.AnswerType;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateDailyRecordRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;
import com.example.metame_backend.domain.diary.support.FakeDailyRecordRepository;
import com.example.metame_backend.domain.diary.support.FakeMetacogTriggerRepository;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("DailyRecordService 단위 테스트")
class DailyRecordServiceTest {

    // 외부 경계(AI, 다른 도메인 서비스)만 mock — DailyRecord/MetacogTrigger 저장소는 fake 사용
    @Mock private DailyQuestionRepositoryPort dailyQuestionRepository;
    @Mock private DiaryAIPort diaryAIPort;
    @Mock private MetacognitionAnalysisService metacognitionAnalysisService;

    private FakeDailyRecordRepository dailyRecordRepository;
    private FakeMetacogTriggerRepository metacogTriggerRepository;
    private DailyRecordService dailyRecordService;

    private final UUID userId = UUID.randomUUID();

    // 2026-11-19 16:00 UTC = 2026-11-20 01:00 KST. UTC 날짜(11-19)와 KST 날짜(11-20)가 다른 순간이다.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-19T16:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate KST_TODAY = LocalDate.of(2026, 11, 20);

    @BeforeEach
    void setUp() {
        dailyRecordRepository = new FakeDailyRecordRepository();
        metacogTriggerRepository = new FakeMetacogTriggerRepository();
        dailyRecordService = new DailyRecordService(
                dailyRecordRepository,
                dailyQuestionRepository,
                metacogTriggerRepository,
                diaryAIPort,
                metacognitionAnalysisService,
                CLOCK,
                new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class)));
    }

    private DailyRecord savedRecord(UUID ownerId, LocalDateTime createdAt) {
        DailyRecord record = DailyRecord.builder()
                .userId(ownerId)
                .createdAt(createdAt)
                .recordedDate(createdAt.toLocalDate())
                .build();
        return dailyRecordRepository.save(record);
    }

    private CreateDailyRecordRequest createRequest(String userAnswer) {
        return new CreateDailyRecordRequest(
                AnswerType.TEXT, userAnswer, null, "happy", "scene desc", true, "moment desc");
    }

    @Nested
    @DisplayName("데일리 기록 생성")
    class CreateDailyRecord {

        @Test
        @DisplayName("오늘 기록이 없으면 정상적으로 생성된다")
        void success() {
            given(diaryAIPort.generateDailyQuestion(any(QuestionType.class), any()))
                    .willReturn("오늘의 질문");
            given(metacognitionAnalysisService.analyze(any())).willReturn(List.of());
            given(metacognitionAnalysisService.replaceTags(any(), any(), any(), any(), any()))
                    .willReturn(MetacognitionSummary.empty());
            // 실제 JPA(GenerationType.UUID)는 save() 호출 시 전달된 엔티티에 직접 id를 채워준다 — mock에서도 동일하게 흉내
            given(dailyQuestionRepository.save(any())).willAnswer(invocation -> {
                DailyQuestion saved = invocation.getArgument(0);
                if (saved.getQuestionId() == null) {
                    ReflectionTestUtils.setField(saved, "questionId", UUID.randomUUID());
                }
                return saved;
            });

            DailyRecordDetailResponse response =
                    dailyRecordService.createDailyRecord(userId, createRequest("오늘 하루를 되돌아봤다"));

            assertThat(response.record().userId()).isEqualTo(userId);
            assertThat(response.questions()).hasSize(1);
            assertThat(response.questions().get(0).userAnswer()).isEqualTo("오늘 하루를 되돌아봤다");
            assertThat(response.questions().get(0).questionText()).isEqualTo("오늘의 질문");
            assertThat(response.triggers()).isEmpty();
        }

        @Test
        @DisplayName("기록 날짜는 KST 달력일로 저장된다 (UTC 날짜 11-19가 아니라 KST 11-20)")
        void recordedDateUsesKst() {
            given(diaryAIPort.generateDailyQuestion(any(QuestionType.class), any())).willReturn("질문");
            given(metacognitionAnalysisService.analyze(any())).willReturn(List.of());
            given(metacognitionAnalysisService.replaceTags(any(), any(), any(), any(), any()))
                    .willReturn(MetacognitionSummary.empty());
            given(dailyQuestionRepository.save(any())).willAnswer(invocation -> {
                DailyQuestion saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "questionId", UUID.randomUUID());
                return saved;
            });

            dailyRecordService.createDailyRecord(userId, createRequest("답변"));

            assertThat(dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, KST_TODAY)).isTrue();
            assertThat(dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, LocalDate.of(2026, 11, 19)))
                    .isFalse();
        }

        @Test
        @DisplayName("AI 분석이 실패하면 기록과 질문을 저장하지 않는다 (재시도 가능)")
        void aiFailure_savesNothing() {
            given(diaryAIPort.generateDailyQuestion(any(QuestionType.class), any())).willReturn("질문");
            given(metacognitionAnalysisService.analyze(any()))
                    .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

            assertThatThrownBy(() -> dailyRecordService.createDailyRecord(userId, createRequest("답변")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
            verify(dailyQuestionRepository, never()).save(any());
            assertThat(dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, KST_TODAY)).isFalse();
        }

        @Test
        @DisplayName("오늘 기록이 이미 존재하면 DIARY_RECORD_ALREADY_EXISTS 예외가 발생한다")
        void alreadyExists_throwsException() {
            // KST 2026-11-20 00:30 기록 = 오늘(KST) 기록
            savedRecord(userId, LocalDateTime.of(2026, 11, 20, 0, 30));

            assertThatThrownBy(() -> dailyRecordService.createDailyRecord(userId, createRequest("답변")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_ALREADY_EXISTS));
        }
    }

    @Nested
    @DisplayName("데일리 기록 목록 조회")
    class ListDailyRecords {

        @Test
        @DisplayName("사용자의 기록만 페이징되어 조회된다")
        void success() {
            savedRecord(userId, LocalDateTime.now().minusDays(1));
            savedRecord(userId, LocalDateTime.now());
            savedRecord(UUID.randomUUID(), LocalDateTime.now());

            DailyRecordListResponse response =
                    dailyRecordService.listDailyRecords(userId, 1, 20, null, null);

            assertThat(response.records()).hasSize(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(2);
            assertThat(response.records()).allMatch(r -> r.userId().equals(userId));
        }

        @Test
        @DisplayName("start_date, end_date로 필터링할 수 있다")
        void filtersByDateRange() {
            savedRecord(userId, LocalDateTime.of(2026, 1, 1, 10, 0));
            savedRecord(userId, LocalDateTime.of(2026, 6, 1, 10, 0));

            DailyRecordListResponse response = dailyRecordService.listDailyRecords(
                    userId, 1, 20, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 6, 30));

            assertThat(response.records()).hasSize(1);
            assertThat(response.records().get(0).recordedAt()).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 0));
        }

        @Test
        @DisplayName("size는 최대 100으로, page는 최소 1로 보정된다")
        void clampsPageAndSize() {
            savedRecord(userId, LocalDateTime.now());

            DailyRecordListResponse response = dailyRecordService.listDailyRecords(userId, 0, 1000, null, null);

            assertThat(response.pageInfo().currentPage()).isEqualTo(1);
            assertThat(response.pageInfo().size()).isEqualTo(100);
        }
    }

    @Nested
    @DisplayName("데일리 기록 상세 조회")
    class GetDailyRecord {

        @Test
        @DisplayName("정상 조회 시 질문/트리거를 포함한 상세 정보를 반환한다")
        void success() {
            DailyRecord record = savedRecord(userId, LocalDateTime.now());
            DailyQuestion question = DailyQuestion.builder()
                    .questionId(UUID.randomUUID())
                    .recordId(record.getRecordId())
                    .questionType(QuestionType.TIME_CONTEXT)
                    .questionText("질문")
                    .answerType(AnswerType.TEXT)
                    .userAnswer("답변")
                    .depthScore(2)
                    .build();
            MetacogTrigger trigger = MetacogTrigger.builder()
                    .recordId(record.getRecordId())
                    .domain(com.example.metame_backend.domain.diary.domain.MetacogDomain.STUDY)
                    .predictedScore(1)
                    .predictedTimeMin(1)
                    .predictedSatisfaction(1)
                    .build();
            metacogTriggerRepository.save(trigger);

            given(dailyQuestionRepository.findByRecordId(record.getRecordId())).willReturn(List.of(question));
            given(metacognitionAnalysisService.getSourceSummary(any(), any()))
                    .willReturn(MetacognitionSummary.empty());

            DailyRecordDetailResponse response = dailyRecordService.getDailyRecord(userId, record.getRecordId());

            assertThat(response.record().recordId()).isEqualTo(record.getRecordId());
            assertThat(response.questions()).hasSize(1);
            assertThat(response.triggers()).hasSize(1);
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            assertThatThrownBy(() -> dailyRecordService.getDailyRecord(userId, UUID.randomUUID()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 기록에 접근하면 FORBIDDEN 예외가 발생한다")
        void otherUsersRecord_throwsForbidden() {
            DailyRecord record = savedRecord(UUID.randomUUID(), LocalDateTime.now());

            assertThatThrownBy(() -> dailyRecordService.getDailyRecord(userId, record.getRecordId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("데일리 기록 수정")
    class UpdateDailyRecord {

        @Test
        @DisplayName("질문이 있으면 답변을 갱신하고 재분석한다")
        void success() {
            DailyRecord record = savedRecord(userId, LocalDateTime.now());
            DailyQuestion question = DailyQuestion.builder()
                    .questionId(UUID.randomUUID())
                    .recordId(record.getRecordId())
                    .questionType(QuestionType.TIME_CONTEXT)
                    .questionText("질문")
                    .answerType(AnswerType.TEXT)
                    .userAnswer("이전 답변")
                    .depthScore(2)
                    .build();
            given(dailyQuestionRepository.findByRecordId(record.getRecordId())).willReturn(List.of(question));
            given(dailyQuestionRepository.findByIdForUpdate(question.getQuestionId())).willReturn(java.util.Optional.of(question));
            given(dailyQuestionRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
            given(metacognitionAnalysisService.analyze("수정된 답변")).willReturn(List.of());
            given(metacognitionAnalysisService.replaceTags(any(), any(), any(), any(), any()))
                    .willReturn(MetacognitionSummary.empty());
            given(metacognitionAnalysisService.getSourceSummary(any(), any()))
                    .willReturn(MetacognitionSummary.empty());

            UpdateDailyRecordRequest request = new UpdateDailyRecordRequest(
                    AnswerType.TEXT, "수정된 답변", null, "sad", "새 장면", false, null);
            DailyRecordDetailResponse response =
                    dailyRecordService.updateDailyRecord(userId, record.getRecordId(), request);

            assertThat(response.questions().get(0).userAnswer()).isEqualTo("수정된 답변");
            assertThat(response.questions().get(0).emotionTag()).isEqualTo("sad");
            verify(dailyQuestionRepository).save(any());
            verify(metacognitionAnalysisService).replaceTags(userId, record.getRecordId(),
                    com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType.DAILY_QUESTION,
                    question.getQuestionId(), List.of());
        }

        @Test
        @DisplayName("AI 재분석이 실패하면 기존 답변을 갱신하지 않는다")
        void aiFailure_keepsExistingAnswer() {
            DailyRecord record = savedRecord(userId, LocalDateTime.now());
            DailyQuestion question = DailyQuestion.builder()
                    .questionId(UUID.randomUUID())
                    .recordId(record.getRecordId())
                    .questionType(QuestionType.TIME_CONTEXT)
                    .questionText("질문")
                    .answerType(AnswerType.TEXT)
                    .userAnswer("이전 답변")
                    .depthScore(2)
                    .build();
            given(dailyQuestionRepository.findByRecordId(record.getRecordId())).willReturn(List.of(question));
            given(metacognitionAnalysisService.analyze("수정된 답변"))
                    .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

            UpdateDailyRecordRequest request = new UpdateDailyRecordRequest(
                    AnswerType.TEXT, "수정된 답변", null, null, null, null, null);

            assertThatThrownBy(() -> dailyRecordService.updateDailyRecord(userId, record.getRecordId(), request))
                    .isInstanceOf(BusinessException.class);
            verify(dailyQuestionRepository, never()).save(any());
            verify(metacognitionAnalysisService, never()).replaceTags(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("질문이 없으면 재분석 없이 기존 기록만 반환한다")
        void noQuestions_skipsReanalysis() {
            DailyRecord record = savedRecord(userId, LocalDateTime.now());
            given(dailyQuestionRepository.findByRecordId(record.getRecordId())).willReturn(List.of());

            UpdateDailyRecordRequest request = new UpdateDailyRecordRequest(
                    AnswerType.TEXT, "답변", null, null, null, null, null);
            DailyRecordDetailResponse response =
                    dailyRecordService.updateDailyRecord(userId, record.getRecordId(), request);

            assertThat(response.questions()).isEmpty();
            verify(metacognitionAnalysisService, never()).analyze(any());
            verify(metacognitionAnalysisService, never()).replaceTags(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            UpdateDailyRecordRequest request = new UpdateDailyRecordRequest(
                    null, "답변", null, null, null, null, null);

            assertThatThrownBy(() -> dailyRecordService.updateDailyRecord(userId, UUID.randomUUID(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 기록을 수정하려 하면 FORBIDDEN 예외가 발생한다")
        void otherUsersRecord_throwsForbidden() {
            DailyRecord record = savedRecord(UUID.randomUUID(), LocalDateTime.now());
            UpdateDailyRecordRequest request = new UpdateDailyRecordRequest(
                    null, "답변", null, null, null, null, null);

            assertThatThrownBy(() -> dailyRecordService.updateDailyRecord(userId, record.getRecordId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("데일리 기록 삭제")
    class DeleteDailyRecord {

        @Test
        @DisplayName("정상 삭제 시 저장소에서 제거된다")
        void success() {
            DailyRecord record = savedRecord(userId, LocalDateTime.now());

            dailyRecordService.deleteDailyRecord(userId, record.getRecordId());

            assertThat(dailyRecordRepository.findById(record.getRecordId())).isEmpty();
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            assertThatThrownBy(() -> dailyRecordService.deleteDailyRecord(userId, UUID.randomUUID()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 기록을 삭제하려 하면 FORBIDDEN 예외가 발생한다")
        void otherUsersRecord_throwsForbidden() {
            DailyRecord record = savedRecord(UUID.randomUUID(), LocalDateTime.now());

            assertThatThrownBy(() -> dailyRecordService.deleteDailyRecord(userId, record.getRecordId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }
}
