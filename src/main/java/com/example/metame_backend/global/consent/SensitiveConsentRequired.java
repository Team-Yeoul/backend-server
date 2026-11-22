package com.example.metame_backend.global.consent;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 민감정보(감정 기록) 처리 동의가 있어야 호출할 수 있는 컨트롤러에 붙인다.
 * 쓰기 요청(POST, PUT, PATCH)만 검사한다. 삭제(DELETE)는 철회 후에도 허용한다.
 * 조회(GET)는 기본적으로 검사하지 않는다. AI 처리를 하는 조회에는 {@code reads = true}를 붙여 검사한다.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SensitiveConsentRequired {

    /** AI 처리를 하는 GET 요청인지. true면 GET도 민감정보 동의를 확인한다. */
    boolean reads() default false;
}
