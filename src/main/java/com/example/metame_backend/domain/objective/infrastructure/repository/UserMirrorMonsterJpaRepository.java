package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.UserMirrorMonsterEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserMirrorMonsterJpaRepository extends JpaRepository<UserMirrorMonsterEntity, UUID> {

    // 도감 개수를 올리기 전에 읽는다. 같은 사용자의 동시 요청이 같은 개수를 읽고 덮어쓰지 않도록 행을 잠근다 (SELECT … FOR UPDATE)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserMirrorMonsterEntity> findByUserIdAndMonsterId(UUID userId, UUID monsterId);

    @Query("SELECT um FROM UserMirrorMonsterEntity um, MirrorMonsterEntity mm "
            + "WHERE um.monsterId = mm.monsterId AND um.userId = :userId "
            + "AND (:category IS NULL OR mm.category = :category)")
    List<UserMirrorMonsterEntity> findAllByUserIdAndCategory(
            @Param("userId") UUID userId, @Param("category") String category);
}
