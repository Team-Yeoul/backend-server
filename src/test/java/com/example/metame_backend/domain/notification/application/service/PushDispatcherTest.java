package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.notification.application.event.NotificationCreated;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.notification.support.FakePushSender;
import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort.PushResult;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.support.FakeDeviceTokenRepository;
import com.example.metame_backend.domain.user.support.FakeNotificationSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("PushDispatcher 단위 테스트")
class PushDispatcherTest {

    private final UUID userId = UUID.randomUUID();
    private FakeDeviceTokenRepository tokens;
    private FakeNotificationSettingsRepository settings;
    private ConsentUseCase consent;
    private FakePushSender sender;
    private PushDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        tokens = new FakeDeviceTokenRepository();
        settings = new FakeNotificationSettingsRepository();
        consent = mock(ConsentUseCase.class);
        when(consent.hasSensitiveConsent(any())).thenReturn(true);
        sender = new FakePushSender();
        dispatcher = new PushDispatcher(tokens, settings, consent, sender);
        tokens.upsert(userId, "token-a", "ANDROID", null);
        tokens.upsert(userId, "token-b", "IOS", null);
    }

    private NotificationCreated event(NotificationType type) {
        return new NotificationCreated(UUID.randomUUID(), userId, type, "제목", "본문", "target-1");
    }

    @Test
    @DisplayName("사용자의 모든 기기에 보내고, 데이터에 종류와 알림 id를 담는다")
    void sendsToEveryDevice() {
        dispatcher.dispatch(event(NotificationType.FRIEND_RESPONSE));

        assertThat(sender.sent()).extracting(m -> m.token()).containsExactlyInAnyOrder("token-a", "token-b");
        assertThat(sender.sent().get(0).data()).containsKeys("type", "notification_id", "target_id");
        assertThat(sender.sent().get(0).data().get("type")).isEqualTo("FRIEND_RESPONSE");
    }

    @Test
    @DisplayName("푸시가 꺼진 사용자에게는 보내지 않는다")
    void respectsPushDisabled() {
        settings.save(NotificationSettings.defaultFor(userId).update(false, LocalTime.of(21, 0), "Asia/Seoul", false));

        dispatcher.dispatch(event(NotificationType.COGNI_FOUND));

        assertThat(sender.sent()).isEmpty();
    }

    @Test
    @DisplayName("민감정보 동의를 철회한 사용자에게는 리포트 푸시를 보내지 않는다")
    void reportPushNeedsSensitiveConsent() {
        when(consent.hasSensitiveConsent(userId)).thenReturn(false);

        dispatcher.dispatch(event(NotificationType.REPORT_READY));
        dispatcher.dispatch(event(NotificationType.RECORD_REMINDER));

        assertThat(sender.sent()).hasSize(2);
        assertThat(sender.sent()).allSatisfy(m -> assertThat(m.data().get("type")).isEqualTo("RECORD_REMINDER"));
    }

    @Test
    @DisplayName("무효 토큰은 지우고, 한 기기의 오류가 다른 기기 발송을 막지 않는다")
    void invalidTokenRemovedAndErrorsIsolated() {
        sender.resultFor("token-a", PushResult.INVALID_TOKEN);
        sender.errorFor("token-b", new IllegalStateException("network"));

        dispatcher.dispatch(event(NotificationType.FRIEND_RESPONSE));

        assertThat(sender.sent()).hasSize(2);
        // 무효 토큰(token-a)만 지우고, 일시 오류가 난 token-b는 남긴다
        assertThat(tokens.findTokensByUserId(userId)).containsExactly("token-b");
    }
}
