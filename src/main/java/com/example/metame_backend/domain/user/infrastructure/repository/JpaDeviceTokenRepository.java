package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.DeviceTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JpaDeviceTokenRepository extends JpaRepository<DeviceTokenEntity, UUID> {

    List<DeviceTokenEntity> findAllByUserId(UUID userId);

    /** 토큰이 이미 있으면 사용자·플랫폼·사용 시각을 바꾼다(기기 소유자 이전). 동시 등록에서도 실패하지 않는다. */
    @Modifying
    @Query(value = "INSERT INTO device_tokens (device_token_id, user_id, token, platform, last_used_at) "
            + "VALUES (gen_random_uuid(), :userId, :token, :platform, :lastUsedAt) "
            + "ON CONFLICT (token) DO UPDATE SET user_id = EXCLUDED.user_id, "
            + "platform = EXCLUDED.platform, last_used_at = EXCLUDED.last_used_at",
            nativeQuery = true)
    int upsert(@Param("userId") UUID userId, @Param("token") String token,
               @Param("platform") String platform, @Param("lastUsedAt") LocalDateTime lastUsedAt);

    @Modifying
    @Query("DELETE FROM DeviceTokenEntity d WHERE d.token = :token")
    void deleteByToken(@Param("token") String token);

    @Modifying
    @Query("DELETE FROM DeviceTokenEntity d WHERE d.userId = :userId AND d.token = :token")
    void deleteByUserIdAndToken(@Param("userId") UUID userId, @Param("token") String token);
}
