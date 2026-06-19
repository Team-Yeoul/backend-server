package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.UserProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserProfileEntity 단위 테스트")
class UserProfileEntityTest {

    private UserProfileEntity buildEntity() {
        return UserProfileEntity.builder()
                .profileId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .userFirstSentence("나는 성장하는 사람이다")
                .selfStrength("문제해결력")
                .othersFeedback("침착하다")
                .favoriteThing("코딩")
                .aiFirstSentence("나는 코딩으로 성장하는 사람이다.")
                .build();
    }

    @Test
    @DisplayName("toDomain()은 모든 필드를 도메인 객체로 변환한다")
    void toDomain() {
        UserProfileEntity entity = buildEntity();

        UserProfile domain = entity.toDomain();

        assertThat(domain.getSelfStrength()).isEqualTo("문제해결력");
        assertThat(domain.getAiFirstSentence()).isEqualTo("나는 코딩으로 성장하는 사람이다.");
        assertThat(domain.getUserFirstSentence()).isEqualTo("나는 성장하는 사람이다");
    }

    @Test
    @DisplayName("fromDomain()은 도메인 객체로부터 Entity를 생성한다")
    void fromDomain() {
        UUID userId = UUID.randomUUID();
        UserProfile domain = UserProfile.builder()
                .profileId(UUID.randomUUID())
                .userId(userId)
                .selfStrength("창의력")
                .othersFeedback("유머가 있다")
                .favoriteThing("음악")
                .aiFirstSentence("나는 창의적인 사람이다.")
                .build();

        UserProfileEntity entity = UserProfileEntity.fromDomain(domain);

        assertThat(entity.getSelfStrength()).isEqualTo("창의력");
        assertThat(entity.getUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("updateAiFirstSentence()는 AI 생성 문장을 변경한다")
    void updateAiFirstSentence() {
        UserProfileEntity entity = buildEntity();
        entity.updateAiFirstSentence("나는 더 성장한 사람이다.");
        assertThat(entity.getAiFirstSentence()).isEqualTo("나는 더 성장한 사람이다.");
    }
}
