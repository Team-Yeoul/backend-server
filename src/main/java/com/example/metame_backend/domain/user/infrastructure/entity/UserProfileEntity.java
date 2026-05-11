package com.example.metame_backend.domain.user.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "user_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "profile_id", updatable = false, nullable = false)
    private UUID profileId;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "self_strength", nullable = false)
    private String selfStrength;

    @Column(name = "others_feedback", nullable = false)
    private String othersFeedback;

    @Column(name = "favorite_thing", nullable = false)
    private String favoriteThing;

    @Column(name = "ai_first_sentence")
    private String aiFirstSentence;

    public void updateAiFirstSentence(String aiFirstSentence) {
        this.aiFirstSentence = aiFirstSentence;
    }
}
