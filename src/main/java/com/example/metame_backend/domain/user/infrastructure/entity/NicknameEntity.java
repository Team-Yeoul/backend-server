package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "nicknames", indexes = {
        @Index(name = "idx_nicknames_user_id", columnList = "user_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class NicknameEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "nickname_id", updatable = false, nullable = false)
    private UUID nicknameId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nickname_type", nullable = false)
    private NicknameType nicknameType;

    @Column(name = "monster_id", nullable = false)
    private UUID monsterId;

    @Column(name = "reason", nullable = false, length = 200)
    private String reason;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Entity를 도메인 모델로 변환한다.
     */
    public Nickname toDomain() {
        return Nickname.builder()
                .nicknameId(nicknameId)
                .userId(userId)
                .nicknameType(nicknameType)
                .monsterId(monsterId)
                .reason(reason)
                .createdBy(createdBy)
                .createdAt(createdAt)
                .build();
    }

    /**
     * 도메인 모델로부터 Entity를 생성한다.
     */
    public static NicknameEntity fromDomain(Nickname nickname) {
        return NicknameEntity.builder()
                .nicknameId(nickname.getNicknameId())
                .userId(nickname.getUserId())
                .nicknameType(nickname.getNicknameType())
                .monsterId(nickname.getMonsterId())
                .reason(nickname.getReason())
                .createdBy(nickname.getCreatedBy())
                .build();
    }
}
