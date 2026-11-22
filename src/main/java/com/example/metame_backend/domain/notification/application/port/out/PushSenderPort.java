package com.example.metame_backend.domain.notification.application.port.out;

import java.util.Map;

/** 기기로 푸시를 보내는 아웃바운드 포트. FCM 등 구현체는 인프라에 둔다. */
public interface PushSenderPort {

    PushResult send(PushMessage message);

    record PushMessage(String token, String title, String body, Map<String, String> data) {
    }

    enum PushResult {
        DELIVERED,
        /** 토큰이 더 이상 유효하지 않다. 호출한 쪽은 토큰을 지운다. */
        INVALID_TOKEN,
        /** 일시적 실패(네트워크, 5xx, 인증 설정 오류 등). 저장된 알림은 그대로 둔다. */
        FAILED,
        /** 푸시 provider가 꺼져 있다(noop). */
        SKIPPED
    }
}
