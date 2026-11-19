package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.domain.diary.support.FakeDailyQuestionRepository;
import com.example.metame_backend.domain.diary.support.FakeDailyRecordRepository;
import com.example.metame_backend.domain.diary.support.FakeTailQuestionRepository;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
@DisplayName("DailyQuestionService 단위 테스트")
class DailyQuestionServiceTest {

    // 외부 경계(AI 호출, 메타인지 분석)만 mock — 저장소는 fake 사용
    @Mock private DiaryAIPort diaryAIPort;
    @Mock private MetacognitionAnalysisService metacognitionAnalysisService;

    private FakeDailyQuestionRepository dailyQuestionRepository;
    private FakeDailyRecordRepository dailyRecordRepository;
    private FakeTailQuestionRepository tailQuestionRepository;
    private DailyQuestionService dailyQuestionService;

    @BeforeEach
    void setUp() {
        dailyQuestionRepository = new FakeDailyQuestionRepository();
        dailyRecordRepository = new FakeDailyRecordRepository();
        tailQuestionRepository = new FakeTailQuestionRepository();
        dailyQuestionService = new DailyQuestionService(
                dailyQuestionRepository,
                dailyRecordRepository,
                tailQuestionRepository,
                diaryAIPort,
                metacognitionAnalysisService,
                new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class))
        );
    }

    private DailyRecord ownedRecord(UUID userId) {
        return dailyRecordRepository.save(DailyRecord.builder()
                .userId(userId)
                .createdAt(LocalDateTime.now())
                .recordedDate(LocalDate.now())
                .build());
    }

    private DailyQuestion ownedQuestion(UUID recordId) {
        return dailyQuestionRepository.save(DailyQuestion.builder()
                .recordId(recordId)
                .questionType(QuestionType.TIME_CONTEXT)
                .questionText("오늘 있었던 일 중 가장 기억에 남는 순간은 무엇인가요?")
                .build());
    }

    private TailQuestion ownedTailQuestion(UUID parentQuestionId) {
        return tailQuestionRepository.save(TailQuestion.builder()
                .parentQuestionId(parentQuestionId)
                .questionText("그 순간 어떤 감정을 느꼈나요?")
                .build());
    }

    @Nested
    @DisplayName("오늘의 질문 조회")
    class GetTodayQuestion {

        @Test
        @DisplayName("AI가 생성한 질문 텍스트와 질문 타입을 반환한다")
        void success() {
            given(diaryAIPort.generateDailyQuestion(any(QuestionType.class), isNull()))
                    .willReturn("오늘 하루 중 가장 몰입했던 순간은 언제였나요?");

            TodayQuestionResponse response = dailyQuestionService.getTodayQuestion(UUID.randomUUID());

            assertThat(response.questionText()).isEqualTo("오늘 하루 중 가장 몰입했던 순간은 언제였나요?");
            assertThat(response.questionType()).isNotNull();
            verify(diaryAIPort).generateDailyQuestion(response.questionType(), null);
        }
    }

    @Nested
    @DisplayName("꼬리 질문 생성")
    class CreateTailQuestion {

        @Test
        @DisplayName("본인의 질문이면 꼬리 질문을 생성한다")
        void success() {
            UUID userId = UUID.randomUUID();
            DailyRecord record = ownedRecord(userId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            given(diaryAIPort.generateTailQuestion(any(), any())).willReturn("조금 더 구체적으로 설명해줄 수 있나요?");

            TailQuestionResponse response = dailyQuestionService.createTailQuestion(userId, question.getQuestionId());

            assertThat(response.tailQuestion().questionText()).isEqualTo("조금 더 구체적으로 설명해줄 수 있나요?");
            assertThat(response.tailQuestion().parentQuestionId()).isEqualTo(question.getQuestionId());
        }

        @Test
        @DisplayName("존재하지 않는 질문이면 DAILY_QUESTION_NOT_FOUND 예외가 발생한다")
        void questionNotFound_throwsException() {
            UUID userId = UUID.randomUUID();

            assertThatThrownBy(() -> dailyQuestionService.createTailQuestion(userId, UUID.randomUUID()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DAILY_QUESTION_NOT_FOUND));
        }

        @Test
        @DisplayName("질문이 속한 기록이 존재하지 않으면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void recordNotFound_throwsException() {
            UUID userId = UUID.randomUUID();
            DailyQuestion question = ownedQuestion(UUID.randomUUID());

            assertThatThrownBy(() -> dailyQuestionService.createTailQuestion(userId, question.getQuestionId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 질문이면 FORBIDDEN 예외가 발생한다")
        void otherUsersQuestion_throwsException() {
            UUID ownerId = UUID.randomUUID();
            UUID otherUserId = UUID.randomUUID();
            DailyRecord record = ownedRecord(ownerId);
            DailyQuestion question = ownedQuestion(record.getRecordId());

            assertThatThrownBy(() -> dailyQuestionService.createTailQuestion(otherUserId, question.getQuestionId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("꼬리 질문 답변 수정")
    class UpdateTailQuestionAnswer {

        @Test
        @DisplayName("본인의 꼬리 질문이면 답변을 저장하고 메타인지 분석 결과를 반환한다")
        void success() {
            UUID userId = UUID.randomUUID();
            DailyRecord record = ownedRecord(userId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            TailQuestion tailQuestion = ownedTailQuestion(question.getQuestionId());
            UpdateTailAnswerRequest request = new UpdateTailAnswerRequest("몰입해서 시간 가는 줄 몰랐어요");
            MetacognitionSummary summary = MetacognitionSummary.builder()
                    .psychologicalTotal(1.0)
                    .observedTotal(1.0)
                    .coreBreadth(1)
                    .fullBreadth(1)
                    .badgeEligible(false)
                    .tags(List.of())
                    .build();
            given(metacognitionAnalysisService.analyze("몰입해서 시간 가는 줄 몰랐어요")).willReturn(List.of());
            given(metacognitionAnalysisService.replaceTags(
                    eq(userId), eq(record.getRecordId()), eq(MetacognitionSourceType.TAIL_QUESTION),
                    eq(tailQuestion.getTailId()), any()))
                    .willReturn(summary);

            TailQuestionResponse response = dailyQuestionService.updateTailQuestionAnswer(
                    userId, question.getQuestionId(), tailQuestion.getTailId(), request);

            assertThat(response.tailQuestion().userAnswer()).isEqualTo("몰입해서 시간 가는 줄 몰랐어요");
            assertThat(response.tailQuestion().metacognition()).isNotNull();
        }

        @Test
        @DisplayName("AI 분석이 실패하면 꼬리 질문 답변을 저장하지 않는다")
        void aiFailure_savesNothing() {
            UUID userId = UUID.randomUUID();
            DailyRecord record = ownedRecord(userId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            TailQuestion tailQuestion = ownedTailQuestion(question.getQuestionId());
            given(metacognitionAnalysisService.analyze("답변"))
                    .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

            assertThatThrownBy(() -> dailyQuestionService.updateTailQuestionAnswer(
                    userId, question.getQuestionId(), tailQuestion.getTailId(), new UpdateTailAnswerRequest("답변")))
                    .isInstanceOf(BusinessException.class);
            assertThat(tailQuestionRepository.findById(tailQuestion.getTailId()).orElseThrow().getUserAnswer())
                    .isNotEqualTo("답변");
        }

        @Test
        @DisplayName("존재하지 않는 질문이면 DAILY_QUESTION_NOT_FOUND 예외가 발생한다")
        void questionNotFound_throwsException() {
            UUID userId = UUID.randomUUID();
            UpdateTailAnswerRequest request = new UpdateTailAnswerRequest("답변");

            assertThatThrownBy(() -> dailyQuestionService.updateTailQuestionAnswer(
                    userId, UUID.randomUUID(), UUID.randomUUID(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DAILY_QUESTION_NOT_FOUND));
        }

        @Test
        @DisplayName("존재하지 않는 꼬리 질문이면 TAIL_QUESTION_NOT_FOUND 예외가 발생한다")
        void tailQuestionNotFound_throwsException() {
            UUID userId = UUID.randomUUID();
            DailyRecord record = ownedRecord(userId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            UpdateTailAnswerRequest request = new UpdateTailAnswerRequest("답변");

            assertThatThrownBy(() -> dailyQuestionService.updateTailQuestionAnswer(
                    userId, question.getQuestionId(), UUID.randomUUID(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TAIL_QUESTION_NOT_FOUND));
        }

        @Test
        @DisplayName("꼬리 질문의 부모 질문 ID가 일치하지 않으면 TAIL_QUESTION_NOT_FOUND 예외가 발생한다")
        void mismatchedParentQuestion_throwsException() {
            UUID userId = UUID.randomUUID();
            DailyRecord record = ownedRecord(userId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            DailyQuestion otherQuestion = ownedQuestion(record.getRecordId());
            TailQuestion tailQuestion = ownedTailQuestion(otherQuestion.getQuestionId());
            UpdateTailAnswerRequest request = new UpdateTailAnswerRequest("답변");

            assertThatThrownBy(() -> dailyQuestionService.updateTailQuestionAnswer(
                    userId, question.getQuestionId(), tailQuestion.getTailId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TAIL_QUESTION_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 질문이면 FORBIDDEN 예외가 발생한다")
        void otherUsersQuestion_throwsException() {
            UUID ownerId = UUID.randomUUID();
            UUID otherUserId = UUID.randomUUID();
            DailyRecord record = ownedRecord(ownerId);
            DailyQuestion question = ownedQuestion(record.getRecordId());
            TailQuestion tailQuestion = ownedTailQuestion(question.getQuestionId());
            UpdateTailAnswerRequest request = new UpdateTailAnswerRequest("답변");

            assertThatThrownBy(() -> dailyQuestionService.updateTailQuestionAnswer(
                    otherUserId, question.getQuestionId(), tailQuestion.getTailId(), request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }
}
