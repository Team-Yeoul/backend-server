package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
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
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    @Column(name = "user_id", updatable = false, nullable = false)
    private UUID userId;

    @Column(name = "username")
    private String username;

    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "google_sub", unique = true)
    private String googleSub;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    @Builder.Default
    private UserRole role = UserRole.USER;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "fast_delete_requested", nullable = false)
    @Builder.Default
    private boolean fastDeleteRequested = false;

    @Column(name = "guardian_consent_at")
    private LocalDateTime guardianConsentAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void updateEmail(String email) {
        this.email = email;
    }

    public void updatePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public User toDomain() {
        return User.builder()
                .userId(userId)
                .username(username)
                .email(email)
                .passwordHash(passwordHash)
                .googleSub(googleSub)
                .role(role)
                .birthDate(birthDate)
                .deletedAt(deletedAt)
                .fastDeleteRequested(fastDeleteRequested)
                .guardianConsentAt(guardianConsentAt)
                .createdAt(createdAt)
                .build();
    }

    public static UserEntity fromDomain(User user) {
        return UserEntity.builder()
                .userId(user.getUserId())
                .username(user.getUsername())
                .email(user.getEmail())
                .passwordHash(user.getPasswordHash())
                .googleSub(user.getGoogleSub())
                .role(user.getRole())
                .birthDate(user.getBirthDate())
                .deletedAt(user.getDeletedAt())
                .fastDeleteRequested(user.isFastDeleteRequested())
                .guardianConsentAt(user.getGuardianConsentAt())
                .build();
    }
}
