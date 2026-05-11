package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.NicknameUseCase;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.presentation.dto.request.CreateNicknameRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameListResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class NicknameController {

    private final NicknameUseCase nicknameUseCase;

    @PostMapping("/v1/users/{userId}/nicknames")
    public ResponseEntity<NicknameResponse> createNickname(
            @PathVariable UUID userId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody CreateNicknameRequest request) {
        NicknameResponse response = nicknameUseCase.createNickname(userId, userDetails.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/v1/users/me/nicknames")
    public ResponseEntity<NicknameListResponse> getMyNicknames(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(required = false) NicknameType type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        NicknameListResponse response = nicknameUseCase.getNicknames(userDetails.getUserId(), type, page, size);
        return ResponseEntity.ok(response);
    }
}
