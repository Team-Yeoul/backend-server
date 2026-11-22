package com.example.metame_backend.domain.user.application.port.in;

import java.util.UUID;

public interface DeviceTokenUseCase {

    void register(UUID userId, String token, String platform);

    void unregister(UUID userId, String token);
}
