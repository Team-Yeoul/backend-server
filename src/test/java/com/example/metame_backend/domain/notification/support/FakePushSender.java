package com.example.metame_backend.domain.notification.support;

import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 보낸 메시지를 기록하고, 토큰별 결과를 미리 정할 수 있는 테스트 대역. */
public class FakePushSender implements PushSenderPort {

    private final List<PushMessage> sent = new ArrayList<>();
    private final Map<String, PushResult> results = new HashMap<>();
    private final Map<String, RuntimeException> errors = new HashMap<>();

    public void resultFor(String token, PushResult result) {
        results.put(token, result);
    }

    public void errorFor(String token, RuntimeException error) {
        errors.put(token, error);
    }

    @Override
    public PushResult send(PushMessage message) {
        sent.add(message);
        if (errors.containsKey(message.token())) {
            throw errors.get(message.token());
        }
        return results.getOrDefault(message.token(), PushResult.DELIVERED);
    }

    public List<PushMessage> sent() {
        return List.copyOf(sent);
    }
}
