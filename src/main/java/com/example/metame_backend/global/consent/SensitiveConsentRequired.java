package com.example.metame_backend.global.consent;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 민감정보(감정 기록) 처리 동의가 있어야 호출할 수 있는 컨트롤러에 붙인다.
 * 쓰기 요청(POST, PUT, PATCH)만 검사한다. 조회(GET)와 삭제(DELETE)는 철회 후에도 허용한다.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SensitiveConsentRequired {
}
