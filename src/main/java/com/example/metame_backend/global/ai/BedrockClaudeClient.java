package com.example.metame_backend.global.ai;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.BedrockRuntimeException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;

// AWS Bedrock(Converse API)으로 Claude 모델을 호출하는 공용 저수준 클라이언트.
// 도메인별 Bedrock*AIClient가 프롬프트 구성/응답 파싱을 각자 담당하고, 실제 AWS 호출만 여기로 위임한다.
// 자격증명은 AWS 기본 자격증명 체인(ECS 태스크 역할 등)을 사용하므로 API 키를 별도 관리하지 않는다.
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockClaudeClient {

    private final BedrockRuntimeClient client;
    private final String modelId;

    public BedrockClaudeClient(
            @Value("${ai.bedrock.region}") String region,
            @Value("${ai.bedrock.model-id}") String modelId) {
        this.modelId = modelId;
        this.client = BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .build();
        log.info("BedrockClaudeClient initialized: region={}, modelId={}", region, modelId);
    }

    public String invoke(String prompt, int maxTokens) {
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
            ConverseResponse response = client.converse(request);
            var content = response.output().message().content();
            if (content.isEmpty()) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Bedrock 응답이 비어있습니다.");
            }
            return content.get(0).text().trim();
        } catch (BedrockRuntimeException e) {
            log.error("Bedrock API error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Bedrock 호출 실패: " + e.getMessage());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Bedrock unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Bedrock 호출 중 오류 발생: " + e.getMessage());
        }
    }
}
