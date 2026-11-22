package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.notification.application.event.NotificationCreated;
import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.application.port.out.NotificationRepositoryPort;
import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService implements NotificationUseCase {

    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private final NotificationRepositoryPort notificationRepository;
    private final ConsentUseCase consentUseCase;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void record(UUID userId, NotificationType type, String title, String body, String targetId) {
        publish(notificationRepository.save(newNotification(userId, type, title, body, targetId, null)));
    }

    @Override
    @Transactional
    public boolean recordOnce(UUID userId, NotificationType type, String title, String body, String targetId,
                              String dedupeKey) {
        // 중복 확인과 저장을 한 번의 INSERT ... ON CONFLICT DO NOTHING으로 한다. 같은 키가 동시에 와도 한쪽만 저장된다.
        Notification notification = newNotification(userId, type, title, body, targetId, dedupeKey);
        if (!notificationRepository.insertIfAbsent(notification)) {
            return false;
        }
        publish(notification);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPage list(UUID userId, String cursor, Integer size) {
        int limit = resolveSize(size);
        // 리포트 알림은 AI 분석 결과라서, 민감정보 동의를 철회한 사용자에게는 보이지 않게 한다.
        boolean includeReport = consentUseCase.hasSensitiveConsent(userId);
        Cursor after = Cursor.decode(cursor);
        List<Notification> rows = after == null
                ? notificationRepository.findFirstPage(userId, includeReport, limit + 1)
                : notificationRepository.findPageAfter(userId, includeReport, after.createdAt(), after.id(), limit + 1);

        boolean hasMore = rows.size() > limit;
        List<Notification> items = hasMore ? rows.subList(0, limit) : rows;
        String nextCursor = hasMore ? Cursor.of(items.get(items.size() - 1)).encode() : null;
        return new NotificationPage(items, nextCursor, notificationRepository.countUnread(userId, includeReport));
    }

    @Override
    @Transactional
    public int markRead(UUID userId, List<UUID> ids) {
        List<UUID> target = ids == null || ids.isEmpty() ? null : ids;
        return notificationRepository.markRead(userId, target, LocalDateTime.now());
    }

    // 푸시는 커밋 뒤에 보낸다(PushDispatcher). 여기서는 이벤트만 알린다.
    private void publish(Notification notification) {
        eventPublisher.publishEvent(new NotificationCreated(notification.notificationId(), notification.userId(),
                notification.type(), notification.title(), notification.body(), notification.targetId()));
    }

    private Notification newNotification(UUID userId, NotificationType type, String title, String body,
                                         String targetId, String dedupeKey) {
        return new Notification(UUID.randomUUID(), userId, type, title, body, targetId, dedupeKey,
                LocalDateTime.now(), null);
    }

    private int resolveSize(Integer size) {
        int value = size == null ? DEFAULT_SIZE : size;
        if (value < 1 || value > MAX_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        return value;
    }

    /** 커서는 (createdAt, id)를 base64url로 감싼 값이다. 앱은 내용을 해석하지 않고 그대로 보낸다. */
    record Cursor(LocalDateTime createdAt, UUID id) {

        static Cursor of(Notification notification) {
            return new Cursor(notification.createdAt(), notification.notificationId());
        }

        String encode() {
            String raw = createdAt + "|" + id;
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        }

        static Cursor decode(String cursor) {
            if (cursor == null || cursor.isBlank()) {
                return null;
            }
            try {
                String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
                String[] parts = raw.split("\\|", 2);
                return new Cursor(LocalDateTime.parse(parts[0]), UUID.fromString(parts[1]));
            } catch (RuntimeException e) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
        }
    }
}
