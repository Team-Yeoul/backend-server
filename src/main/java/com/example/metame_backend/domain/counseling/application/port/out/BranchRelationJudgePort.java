package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;

/** 두 브랜치의 발화 발췌를 보고 관계를 판단하는 포트 (명세 §9 두 번째 단계). */
public interface BranchRelationJudgePort {

    Judgment judge(String topicTitle, String excerptA, String excerptB);

    record Judgment(BranchRelationType type, double confidence, String summary) {

        public static final Judgment NONE = new Judgment(BranchRelationType.NONE, 0, "");
    }
}
