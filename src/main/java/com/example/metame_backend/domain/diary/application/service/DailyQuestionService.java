package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyQuestionUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyQuestionService implements DailyQuestionUseCase {

    private final DailyQuestionRepositoryPort dailyQuestionRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final TailQuestionRepositoryPort tailQuestionRepository;
    private final DiaryAIPort diaryAIPort;
    private final MetacognitionAnalysisService metacognitionAnalysisService;
    private final TransactionTemplate transactionTemplate;

    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();
    private static final Random RANDOM = new SecureRandom();

    // AI 호출은 DB 트랜잭션 밖에서 수행한다(클래스 수준 읽기 전용 트랜잭션을 열지 않도록 NOT_SUPPORTED).
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TodayQuestionResponse getTodayQuestion(UUID userId) {
        QuestionType questionType = QUESTION_TYPES[RANDOM.nextInt(QUESTION_TYPES.length)];
        String questionText = diaryAIPort.generateDailyQuestion(questionType, null);
        return TodayQuestionResponse.of(questionType, questionText);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TailQuestionResponse createTailQuestion(UUID userId, UUID questionId) {
        DailyQuestion parentQuestion = findOwnedQuestion(userId, questionId);
        String questionText = diaryAIPort.generateTailQuestion(
                parentQuestion.getQuestionText(),
                parentQuestion.getUserAnswer()
        );
        TailQuestion tailQuestion = TailQuestion.builder()
                .parentQuestionId(questionId)
                .questionText(questionText)
                .build();
        return TailQuestionResponse.of(tailQuestionRepository.save(tailQuestion));
    }

    /**
     * 꼬리 질문 답변을 저장한다. AI 분석을 먼저 수행하고, 답변 저장과 태그 교체를 한 트랜잭션에서 한다.
     * AI가 실패하면 답변과 기존 태그는 그대로 남는다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public TailQuestionResponse updateTailQuestionAnswer(
            UUID userId,
            UUID questionId,
            UUID tailId,
            UpdateTailAnswerRequest request
    ) {
        DailyQuestion parentQuestion = findOwnedQuestion(userId, questionId);
        DailyRecord record = findOwnedRecord(parentQuestion, userId);
        TailQuestion tailQuestion = tailQuestionRepository.findById(tailId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND));
        if (!tailQuestion.getParentQuestionId().equals(questionId)) {
            throw new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND);
        }
        List<MetacognitionTag> tags = metacognitionAnalysisService.analyze(request.userAnswer());
        return transactionTemplate.execute(status -> {
            TailQuestion saved = tailQuestionRepository.save(tailQuestion.withUserAnswer(request.userAnswer()));
            MetacognitionSummary metacognition = metacognitionAnalysisService.replaceTags(
                    userId,
                    record.getRecordId(),
                    MetacognitionSourceType.TAIL_QUESTION,
                    tailId,
                    tags
            );
            return TailQuestionResponse.of(saved, metacognition);
        });
    }

    private DailyQuestion findOwnedQuestion(UUID userId, UUID questionId) {
        DailyQuestion question = dailyQuestionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));
        findOwnedRecord(question, userId);
        return question;
    }

    private DailyRecord findOwnedRecord(DailyQuestion question, UUID userId) {
        DailyRecord record = dailyRecordRepository.findById(question.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return record;
    }
}
