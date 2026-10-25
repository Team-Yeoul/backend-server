package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.UUID;

/**
 * 사용자의 상담 말투·피드백 방식을 읽는 포트.
 * 값은 온보딩에서 정해서 user 도메인이 저장한다. 구현이 없으면 DefaultUserStyleAdapter가 기본값을 준다.
 */
public interface UserStylePort {
    ConversationStyle styleOf(UUID userId);
}
