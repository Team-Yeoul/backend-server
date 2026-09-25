package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface MessageRevisionRepository extends JpaRepository<MessageRevisionEntity, UUID> {
    List<MessageRevisionEntity> findByMessageIdOrderByRevisionNoAsc(UUID messageId);
}
