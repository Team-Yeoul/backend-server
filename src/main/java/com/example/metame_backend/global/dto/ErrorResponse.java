package com.example.metame_backend.global.dto;

import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String message,
        String code,
        LocalDateTime timestamp,
        String resolution
) {
    public static ErrorResponse of(ErrorCode errorCode) {
        return new ErrorResponse(
                errorCode.getMessage(),
                errorCode.name(),
                LocalDateTime.now(),
                null
        );
    }

    public static ErrorResponse of(ErrorCode errorCode, String message) {
        return new ErrorResponse(
                message,
                errorCode.name(),
                LocalDateTime.now(),
                null
        );
    }

    public static ErrorResponse of(ErrorCode errorCode, String message, String resolution) {
        return new ErrorResponse(
                message,
                errorCode.name(),
                LocalDateTime.now(),
                resolution
        );
    }
}
