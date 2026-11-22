package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.DeviceTokenUseCase;
import com.example.metame_backend.domain.user.presentation.dto.request.DeviceTokenRegisterRequest;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 앱이 받은 푸시 토큰을 등록한다. 로그아웃할 때는 해제한다. */
@Validated
@RestController
@RequestMapping("/v1/users/me/device-tokens")
@RequiredArgsConstructor
public class DeviceTokenController {

    private final DeviceTokenUseCase deviceTokenUseCase;

    @PostMapping
    public ResponseEntity<Void> register(@AuthenticationPrincipal CustomUserDetails userDetails,
                                         @Valid @RequestBody DeviceTokenRegisterRequest request) {
        deviceTokenUseCase.register(userDetails.getUserId(), request.token(), request.platform());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> unregister(@AuthenticationPrincipal CustomUserDetails userDetails,
                                           @RequestParam @NotBlank String token) {
        deviceTokenUseCase.unregister(userDetails.getUserId(), token);
        return ResponseEntity.noContent().build();
    }
}
