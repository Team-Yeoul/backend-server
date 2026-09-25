package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.Map;

public class ResponseTrace {
    private final UUID traceId;
    private final UUID assistantMessageId;
    private Map<String, Object> intentHypotheses;
    private String selectedIntent;
    private double ambiguityScore;
    private int contextResolutionLevel;
    private int responseDepth;
    private Map<String, Object> retrievedContext;
    private String executionRoute;
    private String modelProvider;
    private String modelId;
    private String modelRole;
    private String contextRouterVersion;
    private String retrievalPolicyVersion;
    private String modelRouterVersion;
    private String promptVersion;
    private LocalDateTime createdAt;

    public ResponseTrace(UUID traceId, UUID assistantMessageId) {
        this.traceId = traceId;
        this.assistantMessageId = assistantMessageId;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getTraceId() {
        return traceId;
    }

    public UUID getAssistantMessageId() {
        return assistantMessageId;
    }

    public Map<String, Object> getIntentHypotheses() {
        return intentHypotheses;
    }

    public void setIntentHypotheses(Map<String, Object> intentHypotheses) {
        this.intentHypotheses = intentHypotheses;
    }

    public String getSelectedIntent() {
        return selectedIntent;
    }

    public void setSelectedIntent(String selectedIntent) {
        this.selectedIntent = selectedIntent;
    }

    public double getAmbiguityScore() {
        return ambiguityScore;
    }

    public void setAmbiguityScore(double ambiguityScore) {
        this.ambiguityScore = ambiguityScore;
    }

    public int getContextResolutionLevel() {
        return contextResolutionLevel;
    }

    public void setContextResolutionLevel(int contextResolutionLevel) {
        this.contextResolutionLevel = contextResolutionLevel;
    }

    public int getResponseDepth() {
        return responseDepth;
    }

    public void setResponseDepth(int responseDepth) {
        this.responseDepth = responseDepth;
    }

    public Map<String, Object> getRetrievedContext() {
        return retrievedContext;
    }

    public void setRetrievedContext(Map<String, Object> retrievedContext) {
        this.retrievedContext = retrievedContext;
    }

    public String getExecutionRoute() {
        return executionRoute;
    }

    public void setExecutionRoute(String executionRoute) {
        this.executionRoute = executionRoute;
    }

    public String getModelProvider() {
        return modelProvider;
    }

    public void setModelProvider(String modelProvider) {
        this.modelProvider = modelProvider;
    }

    public String getModelId() {
        return modelId;
    }

    public void setModelId(String modelId) {
        this.modelId = modelId;
    }

    public String getModelRole() {
        return modelRole;
    }

    public void setModelRole(String modelRole) {
        this.modelRole = modelRole;
    }

    public String getContextRouterVersion() {
        return contextRouterVersion;
    }

    public void setContextRouterVersion(String contextRouterVersion) {
        this.contextRouterVersion = contextRouterVersion;
    }

    public String getRetrievalPolicyVersion() {
        return retrievalPolicyVersion;
    }

    public void setRetrievalPolicyVersion(String retrievalPolicyVersion) {
        this.retrievalPolicyVersion = retrievalPolicyVersion;
    }

    public String getModelRouterVersion() {
        return modelRouterVersion;
    }

    public void setModelRouterVersion(String modelRouterVersion) {
        this.modelRouterVersion = modelRouterVersion;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
