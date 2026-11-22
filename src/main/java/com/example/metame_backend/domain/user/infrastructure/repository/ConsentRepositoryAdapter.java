package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.ConsentRepositoryPort;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;
import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentHistoryEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ConsentRepositoryAdapter implements ConsentRepositoryPort {

    private final JpaUserConsentRepository jpaUserConsentRepository;
    private final JpaUserConsentHistoryRepository jpaUserConsentHistoryRepository;

    @PersistenceContext
    private EntityManager entityManager;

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
    @Transactional
    public int purgeWithdrawnBefore(LocalDateTime cutoff) {
        // 이력을 먼저 지운다. 현재 상태가 철회인지 판단하려면 현재 상태 행이 남아 있어야 한다.
        int histories = entityManager.createNativeQuery(
                        "DELETE FROM user_consent_histories h WHERE h.changed_at < :cutoff AND EXISTS "
                                + "(SELECT 1 FROM user_consents c WHERE c.user_id = h.user_id "
                                + "AND c.consent_type = h.consent_type AND c.agreed = FALSE AND c.changed_at < :cutoff)")
                .setParameter("cutoff", cutoff)
                .executeUpdate();
        int current = entityManager.createNativeQuery(
                        "DELETE FROM user_consents WHERE agreed = FALSE AND changed_at < :cutoff")
                .setParameter("cutoff", cutoff)
                .executeUpdate();
        return histories + current;
    }

    @Override
    public void save(UserConsent consent) {
        jpaUserConsentRepository.save(UserConsentEntity.fromDomain(consent));
        jpaUserConsentHistoryRepository.save(UserConsentHistoryEntity.fromDomain(consent));
    }
}
