package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;

import java.util.UUID;

/** 위기 감지 기록 포트. 키워드와 단계, 조치만 남긴다. 대화 원문은 남기지 않는다(§87). */
public interface CrisisLogPort {

    void record(UUID userId, String keyword, CrisisStage stage, CrisisAction action);
}
