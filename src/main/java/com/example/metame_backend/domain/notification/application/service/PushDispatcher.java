package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.notification.application.event.NotificationCreated;
import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort;
import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort.PushMessage;
import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort.PushResult;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.out.DeviceTokenRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.global.config.PushAsyncConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.annotation.Async;

import java.util.Map;

/**
 * 알림이 커밋되면 사용자의 기기로 푸시를 보낸다.
 * 푸시 실패는 알림 저장에 영향을 주지 않는다. 잘못된 토큰만 지운다.
 * 리포트 알림은 민감정보 동의를 철회한 사용자에게 보내지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushDispatcher {

    private final DeviceTokenRepositoryPort deviceTokenRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final ConsentUseCase consentUseCase;
    private final PushSenderPort pushSender;

    @Async(PushAsyncConfig.PUSH_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(NotificationCreated event) {
        dispatch(event);
    }

    void dispatch(NotificationCreated event) {
        if (event.type() == NotificationType.REPORT_READY && !consentUseCase.hasSensitiveConsent(event.userId())) {
            return;
        }
        boolean pushEnabled = notificationSettingsRepository.findByUserId(event.userId())
                .map(NotificationSettings::isPushEnabled)
                .orElse(true);
        if (!pushEnabled) {
            return;
        }
        Map<String, String> data = Map.of(
                "type", event.type().name(),
                "notification_id", event.notificationId().toString(),
                "target_id", event.targetId() == null ? "" : event.targetId());

        for (String token : deviceTokenRepository.findTokensByUserId(event.userId())) {
            try {
                PushResult result = pushSender.send(new PushMessage(token, event.title(), event.body(), data));
                if (result == PushResult.INVALID_TOKEN) {
                    deviceTokenRepository.deleteByToken(token);
                    log.info("Invalid push token removed: userId={}", event.userId());
                } else if (result == PushResult.FAILED) {
                    log.warn("Push failed: userId={}, type={}", event.userId(), event.type());
                }
            } catch (RuntimeException e) {
                log.warn("Push dispatch error: userId={}, type={}", event.userId(), event.type(), e);
            }
        }
    }
}
