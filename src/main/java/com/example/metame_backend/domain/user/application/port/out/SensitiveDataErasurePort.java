package com.example.metame_backend.domain.user.application.port.out;

import java.util.UUID;

/**
 * 민감정보(감정 기록·AI 분석·AI 대화) 즉시 파기 포트.
 * 민감정보 동의를 철회하면 호출한다. 개인정보 보호법 제37조 제3항에 따라 지체 없이 파기한다.
 * 계정은 그대로 두고, 사용자 소유의 민감정보 데이터만 지운다.
 */
public interface SensitiveDataErasurePort {

    void eraseSensitiveData(UUID userId);
}
