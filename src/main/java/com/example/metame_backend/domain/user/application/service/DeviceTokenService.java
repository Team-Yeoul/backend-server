package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.DeviceTokenUseCase;
import com.example.metame_backend.domain.user.application.port.out.DeviceTokenRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceTokenService implements DeviceTokenUseCase {

    private final DeviceTokenRepositoryPort deviceTokenRepository;

    @Override
    @Transactional
    public void register(UUID userId, String token, String platform) {
        deviceTokenRepository.upsert(userId, token, platform, LocalDateTime.now());
    }

    @Override
    @Transactional
    public void unregister(UUID userId, String token) {
        deviceTokenRepository.deleteByUserIdAndToken(userId, token);
    }
}
