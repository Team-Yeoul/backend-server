package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryCorrectionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.MemoryMath;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserStatementKind;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MemoryCorrectionService implements MemoryCorrectionUseCase {

    /**
     * 사용자가 직접 고친 기억의 초기 신뢰도. 명세 §34에서 사용자 정정은 AI 추론보다 우선한다.
     * 설계 기본값이며 문헌 근거는 없다. 근거 행을 만들 수 없는 스키마 제약 때문에 근거 가중치로 표현하지 못한다.
     */
    static final double CORRECTED_CONFIDENCE = MemoryMath.USER_STATED_CONFIDENCE;
    static final String CORRECTION_VERSION = "user-correction";
    static final int MAX_CONTENT_LENGTH = 4000;

    private final MemoryStorePort store;

    @Override
    @Transactional(readOnly = true)
    public List<InsightView> listInsights(UUID userId) {
        LocalDateTime now = LocalDateTime.now();
        return store.findInsightsByUser(userId).stream()
                .filter(i -> i.status() == InsightStatus.ACTIVE || i.status() == InsightStatus.CONTESTED)
                .map(i -> view(i, now))
                .toList();
    }

    @Override
    public InsightView confirm(UUID userId, UUID insightId) {
        UserInsight owned = owned(userId, insightId);
        LocalDateTime now = LocalDateTime.now();
        UserInsight confirmed = store.saveInsight(new UserInsight(owned.insightId(), owned.userId(), owned.insightType(),
                owned.content(), owned.confidence(), owned.stability(), owned.status(), owned.analysisVersion(),
                owned.firstObservedAt(), now, owned.createdAt(), now));
        store.saveEvidence(userEvidence(insightId, EvidencePolarity.SUPPORT, UserStatementKind.EXPLICIT_STATEMENT, now));
        log.info("Insight confirmed by user: insightId={}", insightId);
        return view(confirmed, now);
    }

    @Override
    public InsightView correct(UUID userId, UUID insightId, String newContent) {
        UserInsight old = owned(userId, insightId);
        String content = newContent == null ? "" : newContent.strip().replaceAll("\\s+", " ");
        if (content.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "수정할 내용을 입력해주세요.");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "내용은 " + MAX_CONTENT_LENGTH + "자를 넘을 수 없습니다.");
        }
        LocalDateTime now = LocalDateTime.now();
        store.saveEvidence(userEvidence(insightId, EvidencePolarity.OPPOSE, UserStatementKind.EXPLICIT_CORRECTION, now));
        store.saveInsight(new UserInsight(old.insightId(), old.userId(), old.insightType(), old.content(),
                old.confidence(), old.stability(), InsightStatus.SUPERSEDED, old.analysisVersion(),
                old.firstObservedAt(), old.lastReinforcedAt(), old.createdAt(), now));
        UserInsight replacement = store.saveInsight(new UserInsight(UUID.randomUUID(), userId, old.insightType(),
                content, CORRECTED_CONFIDENCE, old.stability(), InsightStatus.ACTIVE, CORRECTION_VERSION,
                now, now, now, now));
        store.saveEvidence(userEvidence(replacement.insightId(), EvidencePolarity.SUPPORT,
                UserStatementKind.EXPLICIT_CORRECTION, now));
        log.info("Insight corrected by user: oldId={}, newId={}", insightId, replacement.insightId());
        return view(replacement, now);
    }

    @Override
    public void retract(UUID userId, UUID insightId) {
        UserInsight owned = owned(userId, insightId);
        LocalDateTime now = LocalDateTime.now();
        store.saveEvidence(userEvidence(insightId, EvidencePolarity.OPPOSE, UserStatementKind.EXPLICIT_CORRECTION, now));
        store.saveInsight(new UserInsight(owned.insightId(), owned.userId(), owned.insightType(), owned.content(),
                owned.confidence(), owned.stability(), InsightStatus.RETRACTED, owned.analysisVersion(),
                owned.firstObservedAt(), owned.lastReinforcedAt(), owned.createdAt(), LocalDateTime.now()));
    }

    @Override
    public void delete(UUID userId, UUID insightId) {
        owned(userId, insightId);
        store.deleteInsight(insightId);
        log.info("Insight deleted by user: insightId={}", insightId);
    }

    @Override
    public void deleteAllForUser(UUID userId) {
        store.deleteAllForUser(userId);
        log.info("All memory derivatives deleted: userId={}", userId);
    }

    // 사용자 진술 근거는 메시지 없이 저장한다. 사용자 진술은 가중치 1, 명시성 1로 둔다(설계 기본값).
    private InsightEvidence userEvidence(UUID insightId, EvidencePolarity polarity, UserStatementKind kind,
                                         LocalDateTime now) {
        return new InsightEvidence(UUID.randomUUID(), insightId, null, null, polarity, 1.0, 1.0,
                UUID.randomUUID(), 1.0, now, kind);
    }

    // 다른 사용자의 기억은 존재 여부도 드러내지 않도록 NOT_FOUND로 답한다
    private UserInsight owned(UUID userId, UUID insightId) {
        return store.findInsightById(insightId)
                .filter(i -> i.userId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "기억을 찾을 수 없습니다."));
    }

    private InsightView view(UserInsight insight, LocalDateTime now) {
        LocalDateTime anchor = insight.lastReinforcedAt() != null ? insight.lastReinforcedAt() : insight.createdAt();
        double ageDays = Duration.between(anchor, now).toMinutes() / 1440.0;
        return new InsightView(insight.insightId(), insight.insightType(), insight.content(), insight.status(),
                insight.confidence(), insight.stability(), MemoryMath.currentness(ageDays),
                store.findEvidence(insight.insightId()).size(), insight.lastReinforcedAt());
    }
}
