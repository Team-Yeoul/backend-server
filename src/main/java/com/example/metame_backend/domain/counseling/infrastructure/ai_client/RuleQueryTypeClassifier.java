package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.QueryTypePort;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryClassifier;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import org.springframework.stereotype.Component;

/** 단서 단어 규칙으로 질문 유형을 정한다. 모델을 쓸 수 없을 때의 대체 경로다. */
@Component
public class RuleQueryTypeClassifier implements QueryTypePort {

    @Override
    public QueryType classify(String query) {
        return QueryClassifier.classify(query);
    }
}
