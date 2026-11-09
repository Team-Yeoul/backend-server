package com.example.metame_backend.global.ai;

/**
 * Bedrock 호출이 끝날 때마다 알림을 받는다. 호출 지연(모델에 보낸 시점부터 응답까지)과 토큰 수를 기록하는 데 쓴다.
 * 알림 처리가 실패해도 호출 결과에는 영향을 주지 않는다.
 */
public interface ModelCallListener {

    void onCall(ModelCall call);

    /**
     * @param purpose      호출한 도메인 클래스 이름 (예: BedrockMemoryAnalyzer)
     * @param latencyMs    모델에 요청을 보낸 시점부터 응답을 받을 때까지의 시간
     * @param inputTokens  입력 토큰 수 (알 수 없으면 null)
     * @param outputTokens 출력 토큰 수 (알 수 없으면 null)
     */
    record ModelCall(String purpose, String modelId, long latencyMs, Long inputTokens, Long outputTokens,
                     boolean succeeded) {}
}
