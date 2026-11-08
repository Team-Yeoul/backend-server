package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 사용자가 AI의 기억을 보고 고치는 기능 (명세 §34, §35, §86). */
public interface MemoryCorrectionUseCase {

    /** 사용자에게 보여 줄 기억 목록. 대체되거나 철회된 기억은 제외한다. */
    List<InsightView> listInsights(UUID userId);

    /** "맞아요": 기억을 다시 확인했다고 기록한다. */
    InsightView confirm(UUID userId, UUID insightId);

    /** "수정": 기존 기억을 대체 기억으로 바꾼다. 기존 기억은 SUPERSEDED가 된다. */
    InsightView correct(UUID userId, UUID insightId, String newContent);

    /** "맞지 않아요": 기억을 철회한다. 기록은 남는다. */
    void retract(UUID userId, UUID insightId);

    /** "이 기억 삭제": 기억과 근거를 지운다. */
    void delete(UUID userId, UUID insightId);

    /** 계정 탈퇴 시 기억 파생 데이터 전체 삭제 (§86). */
    void deleteAllForUser(UUID userId);

    record InsightView(
            UUID insightId,
            InsightType type,
            String content,
            InsightStatus status,
            double confidence,
            double stability,
            double currentness,
            int evidenceCount,
            LocalDateTime lastReinforcedAt) {}
}
