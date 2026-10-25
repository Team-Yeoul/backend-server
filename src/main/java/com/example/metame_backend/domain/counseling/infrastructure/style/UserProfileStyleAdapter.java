package com.example.metame_backend.domain.counseling.infrastructure.style;

import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.FeedbackStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.SpeechLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * 온보딩에서 저장된 말투·피드백 방식을 user_profiles에서 읽는다 (V30 컬럼).
 * 도메인 간 결합을 피하려고 user 엔티티 대신 SQL로 읽는다.
 * 값이 없거나 enum에 없으면 해당 항목만 기본값으로 바꾼다.
 */
@Component
@RequiredArgsConstructor
public class UserProfileStyleAdapter implements UserStylePort {

    private final JdbcClient jdbc;

    @Override
    public ConversationStyle styleOf(UUID userId) {
        return jdbc.sql("SELECT speech_level, feedback_style FROM user_profiles WHERE user_id = :userId")
                .param("userId", userId)
                .query((rs, row) -> new ConversationStyle(
                        parseSpeech(rs.getString("speech_level")),
                        parseFeedback(rs.getString("feedback_style"))))
                .optional()
                .orElse(ConversationStyle.DEFAULT);
    }

    static SpeechLevel parseSpeech(String value) {
        return parse(value, SpeechLevel.class, ConversationStyle.DEFAULT.speechLevel());
    }

    static FeedbackStyle parseFeedback(String value) {
        return parse(value, FeedbackStyle.class, ConversationStyle.DEFAULT.feedbackStyle());
    }

    private static <E extends Enum<E>> E parse(String value, Class<E> type, E fallback) {
        if (value == null) {
            return fallback;
        }
        return enumValue(type, value.trim()).orElse(fallback);
    }

    private static <E extends Enum<E>> Optional<E> enumValue(Class<E> type, String name) {
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(name)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }
}
