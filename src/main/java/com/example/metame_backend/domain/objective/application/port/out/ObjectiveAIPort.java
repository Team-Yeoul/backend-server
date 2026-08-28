package com.example.metame_backend.domain.objective.application.port.out;

public interface ObjectiveAIPort {

    /**
     * 감정 원문을 3인칭 관찰자 시점의 객관화 문장으로 변환하고,
     * mirror_monsters 카탈로그의 각 태그 코드가 이 텍스트 안에서 몇 회 나타나는지 함께 반환한다.
     */
    ObjectiveAnalysisResult analyze(String originalEmotion);
}
