package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;

/** 의미 판단 아웃바운드 포트. 구현은 Bedrock 모델을 쓴다. */
public interface TopicJudgePort {

    TopicJudgment judge(TopicText candidate, TopicText existing);

    record TopicText(String title, String summary) {}
}
