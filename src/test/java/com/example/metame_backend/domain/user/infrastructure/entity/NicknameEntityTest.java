package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NicknameEntity 단위 테스트")
class NicknameEntityTest {

    private NicknameEntity buildEntity(NicknameType type) {
        return NicknameEntity.builder()
                .nicknameId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .nicknameType(type)
                .monsterId(UUID.randomUUID())
                .reason("항상 질문합니다")
                .createdBy(UUID.randomUUID())
                .build();
    }

    @Test
    @DisplayName("toDomain()은 모든 필드를 도메인 객체로 변환한다")
    void toDomain() {
        NicknameEntity entity = buildEntity(NicknameType.OTHERS);

        Nickname domain = entity.toDomain();

        assertThat(domain.getMonsterId()).isEqualTo(entity.getMonsterId());
        assertThat(domain.getNicknameType()).isEqualTo(NicknameType.OTHERS);
        assertThat(domain.getReason()).isEqualTo("항상 질문합니다");
    }

    @Test
    @DisplayName("fromDomain()은 도메인 객체로부터 Entity를 생성한다")
    void fromDomain() {
        UUID userId = UUID.randomUUID();
        UUID monsterId = UUID.randomUUID();
        Nickname domain = Nickname.builder()
                .nicknameId(UUID.randomUUID())
                .userId(userId)
                .nicknameType(NicknameType.SELF)
                .monsterId(monsterId)
                .reason("스스로 분석합니다")
                .createdBy(userId)
                .build();

        NicknameEntity entity = NicknameEntity.fromDomain(domain);

        assertThat(entity.getMonsterId()).isEqualTo(monsterId);
        assertThat(entity.getNicknameType()).isEqualTo(NicknameType.SELF);
        assertThat(entity.getUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("AI 타입 별명은 createdBy가 null이다")
    void aiNickname_createdByNull() {
        NicknameEntity entity = NicknameEntity.builder()
                .userId(UUID.randomUUID())
                .nicknameType(NicknameType.AI)
                .monsterId(UUID.randomUUID())
                .reason("AI 생성")
                .createdBy(null)
                .build();

        Nickname domain = entity.toDomain();

        assertThat(domain.getCreatedBy()).isNull();
        assertThat(domain.isAiGenerated()).isTrue();
    }
}
