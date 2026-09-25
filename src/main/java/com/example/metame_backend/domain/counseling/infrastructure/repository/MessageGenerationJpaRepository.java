package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageGenerationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MessageGenerationJpaRepository extends JpaRepository<MessageGenerationEntity, UUID> {
    List<MessageGenerationEntity> findByMessageIdOrderByGenerationNoAsc(UUID messageId);
}
