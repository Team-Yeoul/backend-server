package com.example.metame_backend.global.exception;

import com.example.metame_backend.global.config.RequestBodySizeLimitFilter.RequestBodyTooLargeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.HttpInputMessage;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler 입력 검증·크기 매핑")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("스트림으로 본문 한도를 넘은 요청은 413 PAYLOAD_TOO_LARGE로 응답한다")
    void streamedOversizeBecomes413() {
        HttpMessageNotReadableException e = new HttpMessageNotReadableException(
                "read failed", new RequestBodyTooLargeException(64 * 1024), (HttpInputMessage) null);

        ResponseEntity<?> response = handler.handleHttpMessageNotReadableException(e);

        assertThat(response.getStatusCode().value()).isEqualTo(413);
    }

    @Test
    @DisplayName("일반 JSON 파싱 실패는 기존처럼 400으로 응답한다")
    void parseErrorStays400() {
        HttpMessageNotReadableException e = new HttpMessageNotReadableException("bad json", (HttpInputMessage) null);

        ResponseEntity<?> response = handler.handleHttpMessageNotReadableException(e);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @DisplayName("메서드 파라미터 제약 위반은 500이 아니라 400 VALIDATION_FAILED로 응답한다")
    void constraintViolationIs400() {
        ResponseEntity<?> response = handler.handleConstraintViolationException(
                new jakarta.validation.ConstraintViolationException("cursor 길이 초과", Set.of()));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
    }
}
