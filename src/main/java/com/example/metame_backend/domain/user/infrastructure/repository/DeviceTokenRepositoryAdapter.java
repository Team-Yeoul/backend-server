package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.DeviceTokenRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.DeviceTokenEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class DeviceTokenRepositoryAdapter implements DeviceTokenRepositoryPort {

    private final JpaDeviceTokenRepository jpaDeviceTokenRepository;

    @Override
    @Transactional
    public void upsert(UUID userId, String token, String platform, LocalDateTime now) {
        jpaDeviceTokenRepository.upsert(userId, token, platform, now);
    }

    @Override
    public List<String> findTokensByUserId(UUID userId) {
        return jpaDeviceTokenRepository.findAllByUserId(userId).stream()
                .map(DeviceTokenEntity::getToken)
                .toList();
    }

    @Override
    @Transactional
    public void deleteByToken(String token) {
        jpaDeviceTokenRepository.deleteByToken(token);
    }

    @Override
    @Transactional
    public void deleteByUserIdAndToken(UUID userId, String token) {
        jpaDeviceTokenRepository.deleteByUserIdAndToken(userId, token);
    }
}
