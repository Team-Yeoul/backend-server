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
import com.example.metame_backend.domain.diary.presentation.dto.request.UpdateTailQuestionAnswerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private static final QuestionType[] QUESTION_TYPES = QuestionType.values();

    @Override
    public TodayQuestionResponse getTodayQuestion(UUID userId) {
        QuestionType questionType = QUESTION_TYPES[new Random().nextInt(QUESTION_TYPES.length)];
        String questionText = diaryAIPort.generateDailyQuestion(questionType, null);
        return TodayQuestionResponse.of(questionType, questionText);
    }

    @Override
    @Transactional
    public TailQuestionResponse createTailQuestion(UUID userId, UUID questionId) {
        DailyQuestionEntity parentQuestion = dailyQuestionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));

        verifyQuestionOwnership(parentQuestion, userId);

        String tailQuestionText = diaryAIPort.generateTailQuestion(
                parentQuestion.getQuestionText(),
                parentQuestion.getUserAnswer()
        );

        TailQuestionEntity tailQuestion = TailQuestionEntity.builder()
                .parentQuestionId(questionId)
                .questionText(tailQuestionText)
                .build();
        tailQuestion = tailQuestionRepository.save(tailQuestion);

        log.info("TailQuestion created: questionId={}, tailId={}", questionId, tailQuestion.getTailId());
        return TailQuestionResponse.of(tailQuestion);
    }

    @Override
    @Transactional
    public TailQuestionResponse updateTailQuestionAnswer(UUID userId, UUID questionId, UUID tailId,
                                                          UpdateTailQuestionAnswerRequest request) {
        DailyQuestionEntity parentQuestion = dailyQuestionRepository.findById(questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));

        verifyQuestionOwnership(parentQuestion, userId);

        TailQuestionEntity tailQuestion = tailQuestionRepository
                .findByTailIdAndParentQuestionId(tailId, questionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND));

        tailQuestion.updateUserAnswer(request.userAnswer());
        tailQuestion = tailQuestionRepository.save(tailQuestion);

        return TailQuestionResponse.of(tailQuestion);
    }

    private void verifyQuestionOwnership(DailyQuestionEntity question, UUID userId) {
        DailyRecordEntity record = dailyRecordRepository.findById(question.getRecordId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
