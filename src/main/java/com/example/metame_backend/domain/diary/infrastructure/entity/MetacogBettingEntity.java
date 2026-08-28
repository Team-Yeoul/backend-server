package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "metacog_bettings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class MetacogBettingEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "betting_id", updatable = false, nullable = false)
    private UUID bettingId;

    @Column(name = "trigger_id", nullable = false)
    private UUID triggerId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "betting_coin", nullable = false)
    private int bettingCoin;

    @Column(name = "error_margin")
    private Double errorMargin;

    @Column(name = "is_bankrupt")
    private Boolean isBankrupt;

    @Column(name = "reward_coin")
    private Integer rewardCoin;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MetacogBetting toDomain() {
        return MetacogBetting.builder()
                .bettingId(bettingId)
                .triggerId(triggerId)
                .userId(userId)
                .bettingCoin(bettingCoin)
                .errorMargin(errorMargin)
                .isBankrupt(isBankrupt)
                .rewardCoin(rewardCoin)
                .createdAt(createdAt)
                .build();
    }

    public static MetacogBettingEntity fromDomain(MetacogBetting betting) {
        return MetacogBettingEntity.builder()
                .bettingId(betting.getBettingId())
                .triggerId(betting.getTriggerId())
                .userId(betting.getUserId())
                .bettingCoin(betting.getBettingCoin())
                .errorMargin(betting.getErrorMargin())
                .isBankrupt(betting.getIsBankrupt())
                .rewardCoin(betting.getRewardCoin())
                .createdAt(betting.getCreatedAt())
                .build();
    }
}
