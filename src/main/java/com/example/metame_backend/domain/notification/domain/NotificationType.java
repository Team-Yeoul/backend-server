package com.example.metame_backend.domain.notification.domain;

/** 알림함에 보이는 알림 종류. 앱 필터(친구 응답·코그니·리포트·기록)와 맞춘다. */
public enum NotificationType {
    FRIEND_RESPONSE,
    COGNI_FOUND,
    REPORT_READY,
    RECORD_REMINDER
}
