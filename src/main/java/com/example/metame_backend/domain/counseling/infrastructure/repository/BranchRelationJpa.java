package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.BranchRelationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BranchRelationJpa extends JpaRepository<BranchRelationEntity, UUID> {

    List<BranchRelationEntity> findBySessionId(UUID sessionId);

    /** 사용자의 세션에 속한 브랜치 관계를 모두 지운다 (계정 탈퇴, §86). */
    @Modifying
    @Query("delete from BranchRelationEntity r where r.sessionId in "
            + "(select s.sessionId from ChatSessionEntity s where s.userId = :userId)")
    int deleteForUser(@Param("userId") UUID userId);
}
