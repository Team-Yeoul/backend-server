package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "user_id", updatable = false, nullable = false)
    private UUID userId;

    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    @Builder.Default
    private UserRole role = UserRole.USER;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_tier", nullable = false)
    @Builder.Default
    private SubscriptionTier subscriptionTier = SubscriptionTier.FREE;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void updateEmail(String email) {
        this.email = email;
    }

    public void updatePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /**
     * Entity를 도메인 모델로 변환한다.
     */
    public User toDomain() {
        return User.builder()
                .userId(userId)
                .email(email)
                .passwordHash(passwordHash)
                .role(role)
                .birthDate(birthDate)
                .subscriptionTier(subscriptionTier)
                .createdAt(createdAt)
                .build();
    }

    /**
     * 도메인 모델로부터 Entity를 생성한다.
     */
    public static UserEntity fromDomain(User user) {
        return UserEntity.builder()
                .userId(user.getUserId())
                .email(user.getEmail())
                .passwordHash(user.getPasswordHash())
                .role(user.getRole())
                .birthDate(user.getBirthDate())
                .subscriptionTier(user.getSubscriptionTier())
                .build();
    }
}
