package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 동의 저장소 아웃바운드 포트.
 */
public interface ConsentRepositoryPort {

    /** 사용자의 동의 현재 상태 목록 (종류별 최신 한 건). */
    List<UserConsent> findAllByUserId(UUID userId);

    Optional<UserConsent> findByUserIdAndType(UUID userId, ConsentType type);

    /** 현재 상태를 갱신하고 변경 이력을 한 건 추가한다. */
    void save(UserConsent consent);

    /**
     * 철회 상태(agreed=false)로 cutoff 이전에 변경된 이력과 현재 상태를 지운다.
     * 현재 동의 중인 종류의 이력은 지우지 않는다. 지운 행 수를 돌려준다.
     */
    int purgeWithdrawnBefore(java.time.LocalDateTime cutoff);
}
