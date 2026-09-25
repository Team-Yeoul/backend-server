package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageRevisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MessageRevisionJpaRepository extends JpaRepository<MessageRevisionEntity, UUID> {
    List<MessageRevisionEntity> findByMessageIdOrderByRevisionNoAsc(UUID messageId);
}
