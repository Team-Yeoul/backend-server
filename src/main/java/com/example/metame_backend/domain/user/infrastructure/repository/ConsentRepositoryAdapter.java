package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.ConsentRepositoryPort;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;
import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentHistoryEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ConsentRepositoryAdapter implements ConsentRepositoryPort {

    private final JpaUserConsentRepository jpaUserConsentRepository;
    private final JpaUserConsentHistoryRepository jpaUserConsentHistoryRepository;

    @Override
    public List<UserConsent> findAllByUserId(UUID userId) {
        return jpaUserConsentRepository.findAllByIdUserId(userId).stream()
                .map(UserConsentEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<UserConsent> findByUserIdAndType(UUID userId, ConsentType type) {
        return jpaUserConsentRepository.findByIdUserIdAndIdConsentType(userId, type)
                .map(UserConsentEntity::toDomain);
    }

    @Override
    public void save(UserConsent consent) {
        jpaUserConsentRepository.save(UserConsentEntity.fromDomain(consent));
        jpaUserConsentHistoryRepository.save(UserConsentHistoryEntity.fromDomain(consent));
    }
}
