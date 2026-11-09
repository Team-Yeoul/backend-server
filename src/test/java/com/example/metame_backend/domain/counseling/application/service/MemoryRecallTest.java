package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort.Turn;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemoryRecallTest {

    final UUID userId = UUID.randomUUID();

    @Mock MemoryRetrievalUseCase memories;

    @Test
    void emptyContextSkipsRetrieval() {
        assertThat(MemoryRecall.forTurns(memories, userId, List.of())).isEmpty();
        assertThat(MemoryRecall.forTurns(memories, userId, null)).isEmpty();

        verify(memories, never()).search(any(), any(), any(), anyInt());
    }

    @Test
    void lastTurnIsTheQueryAndContentsAreReturned() {
        given(memories.search(userId, "요즘 많이 지쳐요", null, MemoryRecall.MAX_RECALLED_MEMORIES))
                .willReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of(new RetrievedMemory("쉬는 시간이 필요하다", null, 0.9, 0.7))));

        List<String> recalled = MemoryRecall.forTurns(memories, userId, List.of(
                new Turn(ChatRole.ASSISTANT, "안녕하세요"),
                new Turn(ChatRole.USER, "요즘 많이 지쳐요")));

        assertThat(recalled).containsExactly("쉬는 시간이 필요하다");
    }

    @Test
    void retrievalFailureFallsBackToNoMemories() {
        given(memories.search(any(), anyString(), any(), anyInt())).willThrow(new RuntimeException("db down"));

        assertThat(MemoryRecall.forTurns(memories, userId, List.of(new Turn(ChatRole.USER, "hi")))).isEmpty();
    }
}
