package com.example.metame_backend.domain.counseling.domain.pragmatic;

/** 발화가 가리킬 수 있는 의미 후보 (명세 §52). */
public enum SemanticCandidate {
    LITERAL,
    PHATIC,
    CARE,
    OFFER,
    OTHER_REFERENT,
    CALIBRATION_PROBE
}
