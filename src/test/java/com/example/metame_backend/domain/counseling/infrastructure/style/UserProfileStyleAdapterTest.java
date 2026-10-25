package com.example.metame_backend.domain.counseling.infrastructure.style;

import com.example.metame_backend.domain.counseling.domain.ConversationStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.FeedbackStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.SpeechLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@Import(UserProfileStyleAdapter.class)
class UserProfileStyleAdapterTest {

    @Autowired UserProfileStyleAdapter adapter;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void createTable() {
        // 실제 스키마는 V2 + V30. 이 테스트가 필요한 컬럼만 흉내 낸다.
        jdbc.sql("CREATE TABLE IF NOT EXISTS user_profiles (user_id UUID PRIMARY KEY, speech_level VARCHAR(20), feedback_style VARCHAR(20))").update();
    }

    private UUID insert(String speech, String feedback) {
        UUID userId = UUID.randomUUID();
        jdbc.sql("INSERT INTO user_profiles (user_id, speech_level, feedback_style) VALUES (:id, :speech, :feedback)")
                .param("id", userId).param("speech", speech).param("feedback", feedback).update();
        return userId;
    }

    @Test
    void storedValuesAreReturnedAsEnums() {
        UUID userId = insert("FRIENDLY_BANMAL", "EVIDENCE_BASED");

        assertThat(adapter.styleOf(userId))
                .isEqualTo(new ConversationStyle(SpeechLevel.FRIENDLY_BANMAL, FeedbackStyle.EVIDENCE_BASED));
    }

    @Test
    void userWithoutProfileRowGetsDefault() {
        assertThat(adapter.styleOf(UUID.randomUUID())).isEqualTo(ConversationStyle.DEFAULT);
    }

    @Test
    void nullColumnsFallBackPerField() {
        UUID userId = insert(null, "QUESTION");

        assertThat(adapter.styleOf(userId))
                .isEqualTo(new ConversationStyle(ConversationStyle.DEFAULT.speechLevel(), FeedbackStyle.QUESTION));
    }

    @Test
    void unknownValuesFallBackPerField() {
        UUID userId = insert("PIRATE_SPEAK", "NOT_A_STYLE");

        assertThat(adapter.styleOf(userId)).isEqualTo(ConversationStyle.DEFAULT);
    }

    @Test
    void valuesAreMatchedExactlyNotByCase() {
        UUID userId = insert("plain", "frank");

        assertThat(adapter.styleOf(userId)).isEqualTo(ConversationStyle.DEFAULT);
    }

    @Test
    void parserAcceptsSurroundingWhitespace() {
        assertThat(UserProfileStyleAdapter.parseSpeech(" PLAIN ")).isEqualTo(SpeechLevel.PLAIN);
        assertThat(UserProfileStyleAdapter.parseFeedback("FRANK\n")).isEqualTo(FeedbackStyle.FRANK);
    }
}
