package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface JpaNicknameRepository extends JpaRepository<NicknameEntity, UUID> {

    Page<NicknameEntity> findByUserId(UUID userId, Pageable pageable);

    Page<NicknameEntity> findByUserIdAndNicknameType(UUID userId, NicknameType nicknameType, Pageable pageable);

    @Modifying
    @Query("DELETE FROM NicknameEntity n WHERE n.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
