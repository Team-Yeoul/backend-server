package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.TopicJudgePort;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Bedrock으로 두 주제의 관계를 한 단어로 판단한다 (명세 §36 Semantic Judge). */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockTopicJudge implements TopicJudgePort {

    // 20토큰이면 텍스트 블록 없이 끝나는 응답이 실제로 나왔다(라이브 확인). 여유를 둔다.
    static final int MAX_TOKENS = 300;

    private final BedrockClaudeClient bedrock;

    @Override
    public TopicJudgment judge(TopicText candidate, TopicText existing) {
        return parse(bedrock.invoke(prompt(candidate, existing), MAX_TOKENS));
    }

    // 응답 앞의 마크다운(**)이나 공백을 걷고 판단 단어로 시작하는지 본다. 그 밖이면 DISTINCT다. 애매하면 합치지 않는다.
    static TopicJudgment parse(String raw) {
        String text = raw == null ? "" : raw.strip().toUpperCase(Locale.ROOT).replaceFirst("^[^A-Z]+", "");
        for (TopicJudgment judgment : TopicJudgment.values()) {
            if (text.startsWith(judgment.name())) {
                return judgment;
            }
        }
        // 모델 응답은 사용자 대화에서 파생되므로 내용 대신 길이만 남긴다
        log.warn("Topic judgment unparseable, treating as DISTINCT: length={}", raw == null ? 0 : raw.length());
        return TopicJudgment.DISTINCT;
    }

    static String prompt(TopicText candidate, TopicText existing) {
        return """
                두 주제의 관계를 판단하세요. 아래 중 하나의 단어만 출력하세요.

                SAME: 같은 주제를 다르게 표현한 것
                CHILD_OF: 새 주제가 기존 주제의 한 종류(하위)
                PARENT_OF: 새 주제가 기존 주제를 포함하는 상위 주제
                RELATED: 연관은 있지만 상하 관계가 아님
                DISTINCT: 다른 주제

                [기존 주제] %s - %s
                [새 주제] %s - %s
                """.formatted(existing.title(), nullToEmpty(existing.summary()),
                candidate.title(), nullToEmpty(candidate.summary()));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
