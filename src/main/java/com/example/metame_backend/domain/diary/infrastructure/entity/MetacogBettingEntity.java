package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import jakarta.persistence.*;
import lombok.*;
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
    @GeneratedValue(strategy = GenerationType.UUID)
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

    public void submitResult(double errorMargin, boolean isBankrupt, int rewardCoin) {
        this.errorMargin = errorMargin;
        this.isBankrupt = isBankrupt;
        this.rewardCoin = rewardCoin;
    }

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
}
