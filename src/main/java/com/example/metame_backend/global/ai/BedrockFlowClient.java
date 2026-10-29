package com.example.metame_backend.global.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeAsyncClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.*;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockFlowClient {

    private final BedrockAgentRuntimeAsyncClient client;
    private final ObjectMapper objectMapper;

    public BedrockFlowClient(
            @Value("${ai.bedrock.region}") String region,
            ObjectMapper objectMapper
    ) {
        this.client = BedrockAgentRuntimeAsyncClient.builder()
                .region(Region.of(region))
                .build();

        this.objectMapper = objectMapper;
    }

    public JsonNode invoke(String flowId, String aliasId, Object context) {
        try {
            String inputJson = context instanceof String text
                    ? text
                    : objectMapper.writeValueAsString(context);

            InvokeFlowRequest request = InvokeFlowRequest.builder()
                    .flowIdentifier(flowId)
                    .flowAliasIdentifier(aliasId)
                    .inputs(FlowInput.builder()
                            .nodeName("FlowInputNode")
                            .nodeOutputName("document")
                            .content(FlowInputContent.fromDocument(
                                    Document.fromString(inputJson)
                            ))
                            .build())
                    .build();

            AtomicReference<String> output = new AtomicReference<>();
            AtomicReference<FlowCompletionReason> completion =
                    new AtomicReference<>();

            InvokeFlowResponseHandler handler =
                    InvokeFlowResponseHandler.builder()
                            .subscriber(
                                    InvokeFlowResponseHandler.Visitor.builder()
                                            .onFlowOutputEvent(event -> {
                                                Document document =
                                                        event.content().document();

                                                if (document != null) {
                                                    output.set(document.isString()
                                                            ? document.asString()
                                                            : objectMapper.valueToTree(
                                                                    document.unwrap()
                                                            ).toString());
                                                }
                                            })
                                            .onFlowCompletionEvent(event ->
                                                    completion.set(
                                                            event.completionReason()
                                                    )
                                            )
                                            .build()
                            )
                            .build();

            client.invokeFlow(request, handler)
                    .get(90, TimeUnit.SECONDS);

            if (completion.get() != FlowCompletionReason.SUCCESS) {
                throw new IllegalStateException(
                        "Bedrock Flow did not complete successfully"
                );
            }

            if (output.get() == null || output.get().isBlank()) {
                throw new IllegalStateException(
                        "Bedrock Flow returned empty output"
                );
            }

            return objectMapper.readTree(output.get());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Bedrock Flow invocation interrupted", e
            );
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Bedrock Flow invocation failed", e
            );
        }
    }

    @PreDestroy
    public void close() {
        client.close();
    }
}