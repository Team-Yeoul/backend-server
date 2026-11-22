package com.example.metame_backend.domain.diary.domain;

/**
 * 오늘의 기분 5단계. 점수는 0(아주 불쾌함)~4(아주 기분 좋음)이며 앱 화면 번호와 같다.
 */
public enum Mood {
    VERY_UNPLEASANT(0, "아주 불쾌함"),
    UNPLEASANT(1, "불쾌함"),
    NEUTRAL(2, "보통"),
    PLEASANT(3, "기분 좋음"),
    VERY_PLEASANT(4, "아주 기분 좋음");

    private final int score;
    private final String label;

    Mood(int score, String label) {
        this.score = score;
        this.label = label;
    }

    public int getScore() {
        return score;
    }

    public String getLabel() {
        return label;
    }
}
