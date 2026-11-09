package com.example.metame_backend.domain.counseling.domain.crisis;

/**
 * 감지 후 조치. crisis_logs.action_taken 값이다.
 * SAFE_RESPONSE: 사용자 입력에서 감지해 모델을 부르지 않고 안전 응답을 보냈다.
 * AI_BLOCKED: 모델 답변에서 감지해 그 답변을 버리고 안전 응답으로 바꿨다.
 * (명세의 POPUP_SHOWN은 클라이언트 표시라 서버 기록에 없다.)
 */
public enum CrisisAction { SAFE_RESPONSE, AI_BLOCKED }
