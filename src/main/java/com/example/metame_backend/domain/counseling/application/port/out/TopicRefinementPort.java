package com.example.metame_backend.domain.counseling.application.port.out;

import java.util.List;

/**
 * 하위 주제로 나눌지 판단하는 포트 (명세 §37).
 * 기준은 개수가 아니라 흐름이다. 많이 쌓여도 흐름이 같으면 나누지 않는다.
 */
public interface TopicRefinementPort {

    Decision refine(String parentTitle, List<String> occurrenceSummaries);

    /** split이 false면 나누지 않는다. subtopics의 occurrenceIndexes는 입력 요약의 위치다. */
    record Decision(boolean split, List<Subtopic> subtopics) {

        public static final Decision NO_SPLIT = new Decision(false, List.of());
    }

    record Subtopic(String title, String summary, List<Integer> occurrenceIndexes) {}
}
