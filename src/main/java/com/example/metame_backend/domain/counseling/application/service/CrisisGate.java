package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisDetector;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * 위기 감지 관문 (명세 §83). 메인 상담, 사이드 스레드, 임시 채팅이 모두 같은 규칙을 쓴다.
 * 입력에서 감지하면 호출 측은 모델을 부르지 않고 안전 응답을 저장한다. 모델 답변에서 감지하면 그 답변을 버린다.
 * 기록에는 키워드, 단계, 조치만 남고 대화 원문은 남지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrisisGate {

    private final CrisisLogPort crisisLogs;

    /** 사용자 입력을 검사한다. 위기 신호가 있으면 기록하고 안전 응답을 돌려준다. 없으면 빈 값이다. */
    public Optional<String> screenInput(UUID userId, String userText) {
        Optional<String> hit = CrisisDetector.detect(userText);
        if (hit.isEmpty()) {
            return Optional.empty();
        }
        recordCrisis(userId, hit.get(), CrisisStage.INPUT, CrisisAction.SAFE_RESPONSE);
        return Optional.of(CrisisResponses.SAFE_REPLY);
    }

    /** 모델 답변을 검사한다. 위기 신호가 있으면 기록하고 안전 응답을 돌려준다. 없으면 빈 값이다. */
    public Optional<String> screenOutput(UUID userId, String modelReply) {
        Optional<String> hit = CrisisDetector.detect(modelReply);
        if (hit.isEmpty()) {
            return Optional.empty();
        }
        recordCrisis(userId, hit.get(), CrisisStage.OUTPUT, CrisisAction.AI_BLOCKED);
        return Optional.of(CrisisResponses.SAFE_REPLY);
    }

    // 위기 기록은 부가 기록이다. 저장이 실패해도 안전 응답은 보낸다.
    private void recordCrisis(UUID userId, String keyword, CrisisStage stage, CrisisAction action) {
        try {
            crisisLogs.record(userId, keyword, stage, action);
        } catch (RuntimeException e) {
            log.error("Crisis log save failed; safety reply still sent: stage={}", stage, e);
        }
    }
}
