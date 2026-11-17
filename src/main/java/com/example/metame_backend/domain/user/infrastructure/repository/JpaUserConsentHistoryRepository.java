package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.UserConsentHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JpaUserConsentHistoryRepository extends JpaRepository<UserConsentHistoryEntity, UUID> {
}
