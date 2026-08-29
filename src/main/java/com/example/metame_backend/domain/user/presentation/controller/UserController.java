package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.UserUseCase;
import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.*;
import com.example.metame_backend.global.dto.MessageResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserUseCase userUseCase;

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getMyProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userUseCase.getMyProfile(userDetails.getUserId()));
    }

    @GetMapping("/account")
    public ResponseEntity<AccountResponse> getMyAccount(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userUseCase.getMyAccount(userDetails.getUserId()));
    }

    @PatchMapping("/account")
    public ResponseEntity<AccountResponse> updateMyAccount(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(userUseCase.updateMyAccount(userDetails.getUserId(), request));
    }

    @DeleteMapping("/account")
    public ResponseEntity<MessageResponse> deleteMyAccount(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(name = "fast_delete", defaultValue = "false") boolean fastDelete,
            HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        String accessToken = (authHeader != null && authHeader.startsWith("Bearer "))
                ? authHeader.substring(7) : null;
        userUseCase.deleteMyAccount(userDetails.getUserId(), accessToken, fastDelete);
        return ResponseEntity.ok(MessageResponse.success());
    }

    @GetMapping("/terms")
    public ResponseEntity<TermsResponse> getTerms() {
        return ResponseEntity.ok(userUseCase.getTerms());
    }

    @GetMapping("/accuracy")
    public ResponseEntity<CurrentAccuracyResponse> getMyAccuracy(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userUseCase.getMyAccuracy(userDetails.getUserId()));
    }

    @GetMapping("/notification-settings")
    public ResponseEntity<NotificationSettingDto> getMyNotificationSettings(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userUseCase.getMyNotificationSettings(userDetails.getUserId()));
    }

    @PatchMapping("/notification-settings")
    public ResponseEntity<NotificationSettingDto> updateMyNotificationSettings(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UpdateNotificationSettingsRequest request) {
        return ResponseEntity.ok(userUseCase.updateMyNotificationSettings(userDetails.getUserId(), request));
    }
}
