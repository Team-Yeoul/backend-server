package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.support.FakeDeviceTokenRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DeviceTokenService 단위 테스트")
class DeviceTokenServiceTest {

    @Test
    @DisplayName("같은 토큰을 다른 사용자가 등록하면 그 사용자 기기로 옮겨진다")
    void tokenMovesToLatestUser() {
        FakeDeviceTokenRepository repo = new FakeDeviceTokenRepository();
        DeviceTokenService service = new DeviceTokenService(repo);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        service.register(first, "shared-token", "ANDROID");
        service.register(second, "shared-token", "ANDROID");

        assertThat(repo.findTokensByUserId(first)).isEmpty();
        assertThat(repo.findTokensByUserId(second)).containsExactly("shared-token");
    }

    @Test
    @DisplayName("해제는 해당 사용자의 토큰만 지운다")
    void unregisterOnlyOwnToken() {
        FakeDeviceTokenRepository repo = new FakeDeviceTokenRepository();
        DeviceTokenService service = new DeviceTokenService(repo);
        UUID owner = UUID.randomUUID();
        service.register(owner, "t1", "IOS");

        service.unregister(UUID.randomUUID(), "t1");
        assertThat(repo.findTokensByUserId(owner)).containsExactly("t1");

        service.unregister(owner, "t1");
        assertThat(repo.findTokensByUserId(owner)).isEmpty();
    }
}
