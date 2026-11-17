package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaUserConsentRepository extends JpaRepository<UserConsentEntity, UserConsentEntity.Key> {

    List<UserConsentEntity> findAllByIdUserId(UUID userId);

    Optional<UserConsentEntity> findByIdUserIdAndIdConsentType(UUID userId, ConsentType consentType);
}
