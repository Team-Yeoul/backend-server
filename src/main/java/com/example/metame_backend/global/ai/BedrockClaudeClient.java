package com.example.metame_backend.global.ai;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.BedrockRuntimeException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// AWS Bedrock(Converse API)으로 Claude 모델을 호출하는 공용 저수준 클라이언트.
// 도메인별 Bedrock*AIClient가 프롬프트 구성/응답 파싱을 각자 담당하고, 실제 AWS 호출만 여기로 위임한다.
// 자격증명은 AWS 기본 자격증명 체인(ECS 태스크 역할 등)을 사용하므로 API 키를 별도 관리하지 않는다.
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockClaudeClient {

    /** 설정이 없을 때의 기본 타임아웃(초). 설정 키는 ai.bedrock.timeout.* 이다. */
    static final long DEFAULT_API_CALL_TIMEOUT_SECONDS = 60;
    static final long DEFAULT_API_CALL_ATTEMPT_TIMEOUT_SECONDS = 30;

    private final BedrockRuntimeClient client;
    private final String defaultModelId;
    private final List<ModelCallListener> listeners = new CopyOnWriteArrayList<>();

    /** 기본 타임아웃을 쓰는 생성자. 스프링 밖에서 직접 만드는 라이브 테스트용이다. */
    public BedrockClaudeClient(String region, String modelId) {
        this(region, modelId, DEFAULT_API_CALL_TIMEOUT_SECONDS, DEFAULT_API_CALL_ATTEMPT_TIMEOUT_SECONDS);
    }

    /**
     * 외부 AI 호출이 무기한 대기하지 않도록 SDK 타임아웃을 건다.
     * apiCallTimeout은 재시도를 포함한 전체 호출 한도, apiCallAttemptTimeout은 시도 한 번의 한도다.
     */
    @Autowired
    public BedrockClaudeClient(
            @Value("${ai.bedrock.region}") String region,
            @Value("${ai.bedrock.model-id}") String modelId,
            @Value("${ai.bedrock.timeout.api-call-seconds:" + DEFAULT_API_CALL_TIMEOUT_SECONDS + "}") long apiCallTimeoutSeconds,
            @Value("${ai.bedrock.timeout.api-call-attempt-seconds:" + DEFAULT_API_CALL_ATTEMPT_TIMEOUT_SECONDS + "}") long apiCallAttemptTimeoutSeconds) {
        this.defaultModelId = modelId;
        this.client = BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallTimeout(Duration.ofSeconds(apiCallTimeoutSeconds))
                        .apiCallAttemptTimeout(Duration.ofSeconds(apiCallAttemptTimeoutSeconds))
                        .build())
                .build();
        log.info("BedrockClaudeClient initialized: region={}, defaultModelId={}, apiCallTimeoutSeconds={}, attemptTimeoutSeconds={}",
                region, modelId, apiCallTimeoutSeconds, apiCallAttemptTimeoutSeconds);
    }

    public String invoke(String prompt, int maxTokens) {
        return invoke(prompt, maxTokens, defaultModelId);
    }

    @Autowired(required = false)
    void setListeners(List<ModelCallListener> found) {
        listeners.addAll(found);
    }

    public String invoke(String prompt, int maxTokens, String modelId) {
        long started = System.nanoTime();
        try {
            ConverseResponse response = converse(prompt, maxTokens, modelId);
            notifyListeners(modelId, started, response.usage(), true);
            return textOf(response);
        } catch (RuntimeException e) {
            notifyListeners(modelId, started, null, false);
            throw e;
        }
    }

    private ConverseResponse converse(String prompt, int maxTokens, String modelId) {
        Message message = Message.builder()
                .role(ConversationRole.USER)
                .content(ContentBlock.fromText(prompt))
                .build();

        ConverseRequest request = ConverseRequest.builder()
                .modelId(modelId)
                .messages(message)
                .inferenceConfig(InferenceConfiguration.builder().maxTokens(maxTokens).build())
                .build();

        try {
            return client.converse(request);
        } catch (BedrockRuntimeException e) {
            log.error("Bedrock runtime error: {}", e.getClass().getSimpleName(), e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 서비스 일시 오류. 잠시 후 다시 시도해주세요.");
        } catch (Exception e) {
            log.error("Bedrock unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 서비스 처리 중 오류가 발생했습니다. 관리자에게 문의해주세요.");
        }
    }

    private static String textOf(ConverseResponse response) {
        var content = response.output().message().content();
        if (content.isEmpty()) {
            log.warn("Bedrock returned empty response");
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 서비스가 응답하지 않았습니다. 잠시 후 다시 시도해주세요.");
        }
        String text = content.stream()
                .map(ContentBlock::text)
                .filter(t -> t != null && !t.isEmpty())
                .findFirst()
                .orElse(null);
        if (text == null) {
            log.warn("Bedrock returned no text content blocks");
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 서비스가 예상치 못한 형식의 응답을 반환했습니다.");
        }
        return text.trim();
    }

    private void notifyListeners(String modelId, long started, software.amazon.awssdk.services.bedrockruntime.model.TokenUsage usage,
                                 boolean succeeded) {
        long latencyMs = (System.nanoTime() - started) / 1_000_000;
        String purpose = callerPurpose();
        Long in = usage == null || usage.inputTokens() == null ? null : usage.inputTokens().longValue();
        Long out = usage == null || usage.outputTokens() == null ? null : usage.outputTokens().longValue();
        for (ModelCallListener listener : listeners) {
            try {
                listener.onCall(new ModelCallListener.ModelCall(purpose, modelId, latencyMs, in, out, succeeded));
            } catch (RuntimeException e) {
                log.warn("Model call listener failed, ignored: {}", e.getMessage());
            }
        }
    }

    // 호출한 도메인 클래스(global.ai 밖에서 처음 나오는 클래스)를 목적으로 기록한다
    public static String callerPurpose() {
        return StackWalker.getInstance().walk(frames -> frames
                .map(StackWalker.StackFrame::getClassName)
                .filter(name -> name.startsWith("com.example.metame_backend.domain."))
                .map(name -> name.substring(name.lastIndexOf('.') + 1))
                .findFirst()
                .orElse("unspecified"));
    }
}
