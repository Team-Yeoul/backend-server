package com.example.metame_backend.domain.notification.infrastructure.push;

import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 푸시를 보내지 않는다. 로컬과 테스트의 기본값이다(metame.push.provider 미설정 또는 noop). */
@Component
@ConditionalOnProperty(name = "metame.push.provider", havingValue = "noop", matchIfMissing = true)
public class NoopPushSender implements PushSenderPort {

    @Override
    public PushResult send(PushMessage message) {
        return PushResult.SKIPPED;
    }
}
