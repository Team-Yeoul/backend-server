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

    boolean existsByUserIdAndTypeAndDedupeKey(UUID userId, NotificationType type, String dedupeKey);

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
