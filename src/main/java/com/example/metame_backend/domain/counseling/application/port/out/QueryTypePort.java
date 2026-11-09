package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;

/** 질문 유형 판단 포트 (명세 §43, §48 로컬 인코더의 질문 특징). */
public interface QueryTypePort {

    QueryType classify(String query);
}
