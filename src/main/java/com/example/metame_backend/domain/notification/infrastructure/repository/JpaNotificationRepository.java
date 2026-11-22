package com.example.metame_backend.domain.notification.infrastructure.repository;

import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.notification.infrastructure.entity.NotificationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JpaNotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    /** 같은 (사용자, 종류, dedupe_key)가 있으면 아무것도 넣지 않는다. 바뀐 행 수(0 또는 1)를 돌려준다. */
    @Modifying
    @Query(value = "INSERT INTO notifications (notification_id, user_id, type, title, body, target_id, dedupe_key, created_at, read_at) "
            + "VALUES (CAST(:id AS uuid), CAST(:userId AS uuid), :type, :title, :body, "
            + "CAST(:targetId AS varchar), CAST(:dedupeKey AS varchar), :createdAt, CAST(:readAt AS timestamp)) "
            + "ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIgnoringConflicts(@Param("id") UUID id, @Param("userId") UUID userId, @Param("type") String type,
                                @Param("title") String title, @Param("body") String body,
                                @Param("targetId") String targetId, @Param("dedupeKey") String dedupeKey,
                                @Param("createdAt") LocalDateTime createdAt, @Param("readAt") LocalDateTime readAt);

    @Query("SELECT n FROM NotificationEntity n WHERE n.userId = :userId "
            + "AND (:includeReport = TRUE OR n.type <> :reportType) "
            + "ORDER BY n.createdAt DESC, n.id DESC")
    List<NotificationEntity> findFirstPage(@Param("userId") UUID userId,
                                           @Param("includeReport") boolean includeReport,
                                           @Param("reportType") NotificationType reportType,
                                           Pageable pageable);

    @Query("SELECT n FROM NotificationEntity n WHERE n.userId = :userId "
            + "AND (:includeReport = TRUE OR n.type <> :reportType) "
            + "AND (n.createdAt < :createdAt OR (n.createdAt = :createdAt AND n.id < :id)) "
            + "ORDER BY n.createdAt DESC, n.id DESC")
    List<NotificationEntity> findPageAfter(@Param("userId") UUID userId,
                                           @Param("includeReport") boolean includeReport,
                                           @Param("reportType") NotificationType reportType,
                                           @Param("createdAt") LocalDateTime createdAt,
                                           @Param("id") UUID id,
                                           Pageable pageable);

    @Query("SELECT COUNT(n) FROM NotificationEntity n WHERE n.userId = :userId AND n.readAt IS NULL "
            + "AND (:includeReport = TRUE OR n.type <> :reportType)")
    long countUnread(@Param("userId") UUID userId,
                     @Param("includeReport") boolean includeReport,
                     @Param("reportType") NotificationType reportType);

    @Modifying
    @Query("UPDATE NotificationEntity n SET n.readAt = :readAt WHERE n.userId = :userId AND n.readAt IS NULL")
    int markAllRead(@Param("userId") UUID userId, @Param("readAt") LocalDateTime readAt);

    @Modifying
    @Query("UPDATE NotificationEntity n SET n.readAt = :readAt "
            + "WHERE n.userId = :userId AND n.readAt IS NULL AND n.id IN :ids")
    int markReadByIds(@Param("userId") UUID userId, @Param("ids") Collection<UUID> ids,
                      @Param("readAt") LocalDateTime readAt);
}
