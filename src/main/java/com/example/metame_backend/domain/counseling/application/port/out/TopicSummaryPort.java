package com.example.metame_backend.domain.counseling.application.port.out;

import java.util.List;

/** 주제 요약 재구성 포트 (명세 §39 Full Rebuild). 출현 요약들을 한 주제 요약으로 합친다. */
public interface TopicSummaryPort {

    String summarize(String title, List<String> occurrenceSummaries);
}
