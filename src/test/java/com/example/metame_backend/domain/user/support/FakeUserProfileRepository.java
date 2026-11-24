package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.domain.UserProfile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserProfileRepository implements UserProfileRepositoryPort {

    private final Map<UUID, UserProfile> store = new LinkedHashMap<>();

    @Override
    public Optional<UserProfile> findByUserId(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public Optional<UserProfile> findByUserIdForUpdate(UUID userId) {
        return findByUserId(userId);
    }

    @Override
    public boolean existsByUserId(UUID userId) {
        return store.containsKey(userId);
    }

    @Override
    public UserProfile save(UserProfile profile) {
        UUID id = profile.getProfileId() != null ? profile.getProfileId() : UUID.randomUUID();
        UserProfile saved = UserProfile.builder()
                .profileId(id)
                .userId(profile.getUserId())
                .userFirstSentence(profile.getUserFirstSentence())
                .selfStrength(profile.getSelfStrength())
                .othersFeedback(profile.getOthersFeedback())
                .favoriteThing(profile.getFavoriteThing())
                .aiFirstSentence(profile.getAiFirstSentence())
                .firstMonsterId(profile.getFirstMonsterId())
                .firstCogniFeatures(profile.getFirstCogniFeatures())
                .speechLevel(profile.getSpeechLevel())
                .feedbackStyle(profile.getFeedbackStyle())
                .accumulatedInsight(profile.getAccumulatedInsight())
                .insightUpdatedAt(profile.getInsightUpdatedAt())
                .build();
        store.put(profile.getUserId(), saved);
        return saved;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.remove(userId);
    }
}
