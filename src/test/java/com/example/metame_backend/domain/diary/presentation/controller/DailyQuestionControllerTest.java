package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.DailyQuestionUseCase;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.presentation.dto.response.TailQuestionResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.TodayQuestionResponse;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = DailyQuestionController.class)
@DisplayName("DailyQuestionController 단위 테스트")
class DailyQuestionControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean DailyQuestionUseCase dailyQuestionUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private TailQuestion tailQuestionEntity(UUID parentQuestionId, String userAnswer) {
        return TailQuestion.builder()
                .tailId(UUID.randomUUID())
                .parentQuestionId(parentQuestionId)
                .questionText("조금 더 구체적으로 설명해줄 수 있나요?")
                .userAnswer(userAnswer)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Nested
    @DisplayName("GET /v1/daily-questions/today")
    class GetTodayQuestion {

        @Test
        @DisplayName("정상 요청 시 200과 오늘의 질문을 반환한다")
        void success() throws Exception {
            given(dailyQuestionUseCase.getTodayQuestion(testUserId))
                    .willReturn(TodayQuestionResponse.of(QuestionType.TIME_CONTEXT, "오늘 가장 몰입했던 순간은?"));

            mockMvc.perform(get("/v1/daily-questions/today")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.question_type").value("TIME_CONTEXT"))
                    .andExpect(jsonPath("$.question_text").value("오늘 가장 몰입했던 순간은?"));
        }
    }

    @Nested
    @DisplayName("POST /v1/daily-questions/{questionId}/tail-questions")
    class CreateTailQuestion {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 꼬리 질문을 반환한다")
        void success() throws Exception {
            UUID questionId = UUID.randomUUID();
            TailQuestion entity = tailQuestionEntity(questionId, null);
            given(dailyQuestionUseCase.createTailQuestion(eq(testUserId), eq(questionId)))
                    .willReturn(TailQuestionResponse.of(entity));

            mockMvc.perform(post("/v1/daily-questions/{questionId}/tail-questions", questionId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.tail_question.question_text").value("조금 더 구체적으로 설명해줄 수 있나요?"))
                    .andExpect(jsonPath("$.tail_question.parent_question_id").value(questionId.toString()));
        }

        @Test
        @DisplayName("존재하지 않는 질문이면 404를 반환한다")
        void questionNotFound_returns404() throws Exception {
            UUID questionId = UUID.randomUUID();
            given(dailyQuestionUseCase.createTailQuestion(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.DAILY_QUESTION_NOT_FOUND));

            mockMvc.perform(post("/v1/daily-questions/{questionId}/tail-questions", questionId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("다른 사용자의 질문이면 403을 반환한다")
        void forbidden_returns403() throws Exception {
            UUID questionId = UUID.randomUUID();
            given(dailyQuestionUseCase.createTailQuestion(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(post("/v1/daily-questions/{questionId}/tail-questions", questionId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("PATCH /v1/daily-questions/{questionId}/tail-questions/{tailId}")
    class UpdateTailQuestionAnswer {

        @Test
        @DisplayName("정상 요청 시 200과 수정된 답변을 반환한다")
        void success() throws Exception {
            UUID questionId = UUID.randomUUID();
            UUID tailId = UUID.randomUUID();
            TailQuestion entity = tailQuestionEntity(questionId, "몰입해서 시간 가는 줄 몰랐어요");
            given(dailyQuestionUseCase.updateTailQuestionAnswer(eq(testUserId), eq(questionId), eq(tailId), any()))
                    .willReturn(TailQuestionResponse.of(entity));

            mockMvc.perform(patch("/v1/daily-questions/{questionId}/tail-questions/{tailId}", questionId, tailId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"user_answer\":\"몰입해서 시간 가는 줄 몰랐어요\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tail_question.user_answer").value("몰입해서 시간 가는 줄 몰랐어요"));
        }

        @Test
        @DisplayName("답변이 비어 있으면 400을 반환한다")
        void blankAnswer_returns400() throws Exception {
            UUID questionId = UUID.randomUUID();
            UUID tailId = UUID.randomUUID();

            mockMvc.perform(patch("/v1/daily-questions/{questionId}/tail-questions/{tailId}", questionId, tailId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"user_answer\":\"\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("존재하지 않는 꼬리 질문이면 404를 반환한다")
        void tailQuestionNotFound_returns404() throws Exception {
            UUID questionId = UUID.randomUUID();
            UUID tailId = UUID.randomUUID();
            given(dailyQuestionUseCase.updateTailQuestionAnswer(any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.TAIL_QUESTION_NOT_FOUND));

            mockMvc.perform(patch("/v1/daily-questions/{questionId}/tail-questions/{tailId}", questionId, tailId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"user_answer\":\"답변\"}"))
                    .andExpect(status().isNotFound());
        }
    }
}
