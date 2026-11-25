package com.example.metame_backend.domain.notification.presentation.controller;

import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.presentation.dto.request.NotificationReadRequest;
import com.example.metame_backend.domain.notification.presentation.dto.response.NotificationReadResponse;
import com.example.metame_backend.domain.notification.presentation.dto.response.NotificationResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationUseCase notificationUseCase;

    @GetMapping
    public ResponseEntity<NotificationResponse.ListResponse> list(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(required = false) @Size(max = 200) String cursor,
            @RequestParam(required = false) Integer size) {
        NotificationUseCase.NotificationPage page =
                notificationUseCase.list(userDetails.getUserId(), cursor, size);
        return ResponseEntity.ok(new NotificationResponse.ListResponse(
                page.items().stream().map(NotificationResponse::from).toList(),
                page.nextCursor(),
                page.unreadCount()));
    }

    @PostMapping("/read")
    public ResponseEntity<NotificationReadResponse> markRead(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody(required = false) NotificationReadRequest request) {
        int count = notificationUseCase.markRead(userDetails.getUserId(),
                request == null ? null : request.ids());
        return ResponseEntity.ok(new NotificationReadResponse(count));
    }
}
