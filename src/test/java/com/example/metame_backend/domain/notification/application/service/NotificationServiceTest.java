package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase.NotificationPage;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.notification.support.FakeNotificationRepository;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("NotificationService 단위 테스트")
class NotificationServiceTest {

    private final UUID userId = UUID.randomUUID();
    private ConsentUseCase consentUseCase;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        consentUseCase = mock(ConsentUseCase.class);
        when(consentUseCase.hasSensitiveConsent(any())).thenReturn(true);
        service = new NotificationService(new FakeNotificationRepository(), consentUseCase,
                mock(org.springframework.context.ApplicationEventPublisher.class));
    }

    @Test
    @DisplayName("최신순으로 나누어 보내고, 다음 커서로 끝까지 가져올 수 있다")
    void pagesThroughAllNotificationsNewestFirst() {
        for (int i = 0; i < 5; i++) {
            service.record(userId, NotificationType.FRIEND_RESPONSE, "t" + i, "b", null);
        }

        List<String> titles = new ArrayList<>();
        String cursor = null;
        do {
            NotificationPage page = service.list(userId, cursor, 2);
            page.items().forEach(n -> titles.add(n.title()));
            cursor = page.nextCursor();
        } while (cursor != null);

        assertThat(titles).containsExactly("t4", "t3", "t2", "t1", "t0");
    }

    @Test
    @DisplayName("읽지 않은 개수를 돌려주고, 읽음 처리하면 줄어든다. 빈 ids는 모두 읽음이다")
    void unreadCountAndMarkRead() {
        service.record(userId, NotificationType.COGNI_FOUND, "a", "b", null);
        service.record(userId, NotificationType.COGNI_FOUND, "c", "d", null);
        assertThat(service.list(userId, null, null).unreadCount()).isEqualTo(2);

        assertThat(service.markRead(userId, List.of())).isEqualTo(2);
        assertThat(service.list(userId, null, null).unreadCount()).isZero();
    }

    @Test
    @DisplayName("민감정보 동의를 철회한 사용자에게는 리포트 알림을 보여 주지 않는다")
    void hidesReportNotificationsWithoutSensitiveConsent() {
        service.record(userId, NotificationType.REPORT_READY, "리포트", "b", null);
        service.record(userId, NotificationType.RECORD_REMINDER, "기록", "b", null);
        when(consentUseCase.hasSensitiveConsent(userId)).thenReturn(false);

        NotificationPage page = service.list(userId, null, null);

        assertThat(page.items()).extracting(n -> n.type()).containsExactly(NotificationType.RECORD_REMINDER);
        assertThat(page.unreadCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 사용자의 알림은 읽음 처리되지 않는다")
    void markReadOnlyTouchesOwnNotifications() {
        UUID other = UUID.randomUUID();
        service.record(other, NotificationType.COGNI_FOUND, "남의 것", "b", null);

        assertThat(service.markRead(userId, null)).isZero();
        assertThat(service.list(other, null, null).unreadCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 dedupeKey의 알림은 한 번만 저장된다")
    void recordOnceSkipsDuplicates() {
        assertThat(service.recordOnce(userId, NotificationType.RECORD_REMINDER, "t", "b", null, "REMINDER:2026-11-22"))
                .isTrue();
        assertThat(service.recordOnce(userId, NotificationType.RECORD_REMINDER, "t", "b", null, "REMINDER:2026-11-22"))
                .isFalse();
        assertThat(service.list(userId, null, null).items()).hasSize(1);
    }

    @Test
    @DisplayName("잘못된 커서와 크기는 거부한다")
    void rejectsInvalidCursorAndSize() {
        assertThatThrownBy(() -> service.list(userId, "not-a-cursor", null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
        assertThatThrownBy(() -> service.list(userId, null, 0))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.list(userId, null, 101))
                .isInstanceOf(BusinessException.class);
    }
}
