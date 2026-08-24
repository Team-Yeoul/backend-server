package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.UserMirrorMonsterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserMirrorMonsterJpaRepository extends JpaRepository<UserMirrorMonsterEntity, UUID> {

    Optional<UserMirrorMonsterEntity> findByUserIdAndMonsterId(UUID userId, UUID monsterId);

    @Query("SELECT um FROM UserMirrorMonsterEntity um, MirrorMonsterEntity mm "
            + "WHERE um.monsterId = mm.monsterId AND um.userId = :userId "
            + "AND (:category IS NULL OR mm.category = :category)")
    List<UserMirrorMonsterEntity> findAllByUserIdAndCategory(
            @Param("userId") UUID userId, @Param("category") String category);
}
