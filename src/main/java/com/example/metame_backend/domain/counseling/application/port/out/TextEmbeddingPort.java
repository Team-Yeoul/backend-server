package com.example.metame_backend.domain.counseling.application.port.out;

/** 텍스트 임베딩 아웃바운드 포트. 구현은 온디바이스 Ollama 등 로컬 모델을 쓴다 (원문을 외부로 보내지 않는다). */
public interface TextEmbeddingPort {
    float[] embed(String text);
    int dimension();
}
