package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.example.metame_backend.domain.counseling.presentation.dto.request.AnchorMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.TempChatSaveRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.ThreadMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.TempChatReplyResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.TempChatResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.TempChatSaveResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/counseling-sessions/{sessionId}")
@RequiredArgsConstructor
public class CounselingTempChatController {

    private final TempChatUseCase tempChatUseCase;

    @PostMapping("/branches/{branchId}/temp-chats")
    public ResponseEntity<TempChatResponse> startTempChat(
            @PathVariable UUID sessionId,
            @PathVariable UUID branchId,
            @Valid @RequestBody AnchorMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        TempChatThread thread = tempChatUseCase.start(
                userDetails.getUserId(), sessionId, branchId, request.anchorMessageId());
        return ResponseEntity.status(HttpStatus.CREATED).body(TempChatResponse.of(thread));
    }

    @GetMapping("/temp-chats/{tempChatId}")
    public ResponseEntity<TempChatResponse> getTempChat(
            @PathVariable UUID sessionId,
            @PathVariable UUID tempChatId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(TempChatResponse.of(
                tempChatUseCase.get(userDetails.getUserId(), sessionId, tempChatId)));
    }

    @PostMapping("/temp-chats/{tempChatId}/messages")
    public ResponseEntity<TempChatReplyResponse> sendMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID tempChatId,
            @Valid @RequestBody ThreadMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var reply = tempChatUseCase.sendUserMessage(
                userDetails.getUserId(), sessionId, tempChatId, request.content());
        return ResponseEntity.status(HttpStatus.CREATED).body(TempChatReplyResponse.of(reply));
    }

    // 버리기
    @DeleteMapping("/temp-chats/{tempChatId}")
    public ResponseEntity<Void> discardTempChat(
            @PathVariable UUID sessionId,
            @PathVariable UUID tempChatId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        tempChatUseCase.discard(userDetails.getUserId(), sessionId, tempChatId);
        return ResponseEntity.noContent().build();
    }

    // 저장: SIDE_THREAD(이 브랜치에 저장) / NEW_BRANCH(새 브랜치로 저장)
    @PostMapping("/temp-chats/{tempChatId}/save")
    public ResponseEntity<TempChatSaveResponse> saveTempChat(
            @PathVariable UUID sessionId,
            @PathVariable UUID tempChatId,
            @Valid @RequestBody TempChatSaveRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var result = tempChatUseCase.save(userDetails.getUserId(), sessionId, tempChatId, request.mode());
        return ResponseEntity.status(HttpStatus.CREATED).body(TempChatSaveResponse.of(result));
    }
}
