package com.example.metame_backend.domain.counseling.domain.crisis;

/** 위기 상황의 고정 안전 응답. 모델 답변 대신 보낸다. 자살예방 상담전화 109와 119를 안내한다. */
public final class CrisisResponses {

    public static final String SAFE_REPLY = "지금 많이 힘드신 것 같아요. 혼자 감당하지 않으셔도 됩니다. "
            + "지금 바로 도움을 받으실 수 있도록 자살예방 상담전화 109(24시간)에 연락해 주세요. "
            + "위험이 바로 느껴지면 119에 연락하거나, 가까운 사람에게 지금 곁에 있어 달라고 말해 주세요.";

    private CrisisResponses() {}
}
