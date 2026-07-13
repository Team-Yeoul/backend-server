package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.DailyQuestionUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.TailQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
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

    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();
    private static final Random RANDOM = new SecureRandom();

    @Override
    public TodayQuestionResponse getTodayQuestion(UUID userId) {
        QuestionType questionType = QUESTION_TYPES[RANDOM.nextInt(QUESTION_TYPES.length)];
        String questionText = diaryAIPort.generateDailyQuestion(questionType, null);
        return TodayQuestionResponse.of(questionType, questionText);
    }

    @Override
    @Transactional
    public TailQuestionResponse createTailQuestion(UUID userId, UUID questionId) {
        DailyQuestionEntity parentQuestion = findOwnedQuestion(userId, questionId);
        String questionText = diaryAIPort.generateTailQuestion(
                parentQuestion.getQuestionText(),
                parentQuestion.getUserAnswer()
        );
        TailQuestionEntity tailQuestion = TailQuestionEntity.builder()
                .parentQuestionId(questionId)
                .questionText(questionText)
                .build();
        return TailQuestionResponse.of(tailQuestionRepository.save(tailQuestion));
    }

    @Override
    @Transactional
    public TailQuestionResponse updateTailQuestionAnswer(
            UUID userId,
            UUID questionId,
            UUID tailId,
            UpdateTailAnswerRequest request
    ) {
        DailyQuestionEntity parentQuestion = findOwnedQuestion(userId, questionId);
        DailyRecordEntity record = findOwnedRecord(parentQuestion, userId);
        TailQuestionEntity tailQuestion = tailQuestionRepository.findById(tailId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND));
        if (!tailQuestion.getParentQuestionId().equals(questionId)) {
            throw new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND);
        }
        tailQuestion.updateAnswer(request.userAnswer());
        tailQuestion = tailQuestionRepository.save(tailQuestion);
        MetacognitionSummary metacognition = metacognitionAnalysisService.analyzeAndSave(
                userId,
                record.getRecordId(),
                MetacognitionSourceType.TAIL_QUESTION,
                tailId,
                request.userAnswer()
        );
        return TailQuestionResponse.of(tailQuestion, metacognition);
    }

    private DailyQuestionEntity findOwnedQuestion(UUID userId, UUID questionId) {
        DailyQuestionEntity question = dailyQuestionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));
        findOwnedRecord(question, userId);
        return question;
    }

    private DailyRecordEntity findOwnedRecord(DailyQuestionEntity question, UUID userId) {
        DailyRecordEntity record = dailyRecordRepository.findById(question.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return record;
    }
}
