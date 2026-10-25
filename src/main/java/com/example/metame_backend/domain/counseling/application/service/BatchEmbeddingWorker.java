package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.BatchEmbeddingStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 닫힌 배치의 내용을 임베딩해서 저장한다. 메시지 저장 요청 밖에서 돌기 때문에 AI 장애가 채팅을 막지 않는다.
 * 실패한 배치는 PENDING으로 남아 다음 주기에 다시 시도한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.embedding.worker-enabled", havingValue = "true", matchIfMissing = true)
public class BatchEmbeddingWorker {

    /** 임베딩 입력 상한(문자). Titan V2 입력 한도(8192 토큰)를 넘지 않도록 한국어 토큰 비율을 감안해 보수적으로 잡는다. */
    static final int MAX_TEXT_CHARS = 4000;

    private final ChatBatchRepositoryPort batches;
    private final ChatMessageRepositoryPort messages;
    private final TextEmbeddingPort embedding;
    private final BatchEmbeddingStorePort store;

    @Scheduled(fixedDelayString = "${ai.embedding.worker-delay-ms:60000}")
    public void embedPendingBatches() {
        for (ChatBatch batch : batches.findPendingClosed()) {
            try {
                embedOne(batch);
            } catch (RuntimeException e) {
                // 한 배치의 실패가 나머지를 막지 않게 한다. PENDING으로 남으므로 다음 주기에 재시도한다.
                log.warn("Batch embedding failed, will retry: batchId={}, reason={}", batch.getBatchId(), e.getMessage());
            }
        }
    }

    void embedOne(ChatBatch batch) {
        String text = buildText(batch.getBatchId());
        if (text.isBlank()) {
            store.markDoneWithoutEmbedding(batch.getBatchId());
            return;
        }
        float[] vector = embedding.embed(text);
        if (vector.length != embedding.dimension()) {
            throw new IllegalStateException("임베딩 차원 불일치: expected=" + embedding.dimension() + ", actual=" + vector.length);
        }
        store.save(batch.getBatchId(), vector);
    }

    // 배치 안 메시지의 활성 내용을 순서대로 잇는다
    String buildText(UUID batchId) {
        List<String> lines = new ArrayList<>();
        for (UUID messageId : batches.findMessageIds(batchId)) {
            activeContent(messageId).filter(content -> !content.isBlank()).ifPresent(lines::add);
        }
        String joined = String.join("\n", lines);
        return joined.length() > MAX_TEXT_CHARS ? joined.substring(0, MAX_TEXT_CHARS) : joined;
    }

    private Optional<String> activeContent(UUID messageId) {
        Optional<ChatMessage> message = messages.findById(messageId);
        if (message.isEmpty() || message.get().getActiveRevisionId() == null) {
            return Optional.empty();
        }
        return messages.findRevisionById(message.get().getActiveRevisionId())
                .filter(revision -> revision.getMessageId().equals(messageId))
                .map(MessageRevision::getContent);
    }
}
