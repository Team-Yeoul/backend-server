package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.DeviceTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaDeviceTokenRepository extends JpaRepository<DeviceTokenEntity, UUID> {

    Optional<DeviceTokenEntity> findByToken(String token);

    List<DeviceTokenEntity> findAllByUserId(UUID userId);

    @Modifying
    @Query("DELETE FROM DeviceTokenEntity d WHERE d.token = :token")
    void deleteByToken(@Param("token") String token);

    @Modifying
    @Query("DELETE FROM DeviceTokenEntity d WHERE d.userId = :userId AND d.token = :token")
    void deleteByUserIdAndToken(@Param("userId") UUID userId, @Param("token") String token);
}
