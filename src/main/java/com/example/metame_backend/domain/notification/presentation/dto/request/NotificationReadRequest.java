package com.example.metame_backend.domain.notification.presentation.dto.request;

import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** ids를 비우거나 본문을 보내지 않으면 모든 알림을 읽음 처리한다. */
public record NotificationReadRequest(@Size(max = 100) List<UUID> ids) {
}
