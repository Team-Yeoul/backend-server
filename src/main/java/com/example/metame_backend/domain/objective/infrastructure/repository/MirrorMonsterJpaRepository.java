package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MirrorMonsterJpaRepository extends JpaRepository<MirrorMonsterEntity, UUID> {

    List<MirrorMonsterEntity> findAllByConditionType(String conditionType);

    // MirrorMonster.hasIcon()(String.isBlank)과 같게, 공백·탭·줄바꿈만 있는 값도 아이콘 없음으로 본다.
    // JPQL trim은 스페이스만 지우므로 PostgreSQL 정규식(\S: 공백이 아닌 문자)을 쓰는 네이티브 쿼리로 거른다.
    @Query(value = "select * from mirror_monsters where icon_url ~ '\\S'",
            countQuery = "select count(*) from mirror_monsters where icon_url ~ '\\S'",
            nativeQuery = true)
    Page<MirrorMonsterEntity> findAllWithIcon(Pageable pageable);
}
