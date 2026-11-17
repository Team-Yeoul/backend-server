package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.presentation.dto.request.GenerateReplyRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.ReviseMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.request.SendMessageRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageListResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.MessageResponse;
import com.example.metame_backend.domain.counseling.presentation.dto.response.SendMessageResponse;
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
@RequestMapping("/v1/counseling-sessions/{sessionId}/messages")
@RequiredArgsConstructor
public class CounselingMessageController {

    private final SendChatMessageUseCase sendMessageUseCase;
    private final GenerateCounselingReplyUseCase replyUseCase;

    @PostMapping
    public ResponseEntity<SendMessageResponse> sendMessage(
            @PathVariable UUID sessionId,
            @Valid @RequestBody SendMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (request.shouldGenerateReply()) {
            var result = replyUseCase.sendUserMessage(
                    userDetails.getUserId(), sessionId, request.branchId(), request.content());
            return ResponseEntity.status(HttpStatus.CREATED).body(SendMessageResponse.of(result));
        }
        ChatMessageResult message = sendMessageUseCase.sendMessage(
                userDetails.getUserId(),
                sessionId,
                request.branchId(),
                ChatRole.valueOf(request.role()),
                request.content()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(SendMessageResponse.of(message, null, "NOT_REQUESTED"));
    }

    // 직전 AI 답변 생성이 실패(reply_status=FAILED)했을 때 재시도용
    @PostMapping("/reply")
    public ResponseEntity<MessageResponse> generateReply(
            @PathVariable UUID sessionId,
            @Valid @RequestBody GenerateReplyRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessageResult reply = replyUseCase.replyToLatest(userDetails.getUserId(), sessionId, request.branchId());
        return ResponseEntity.status(HttpStatus.CREATED).body(MessageResponse.of(reply));
    }

    // AI 답변 재생성: 같은 Assistant 메시지의 새 Generation으로 저장하고 선택한다
    @PostMapping("/{messageId}/regenerate")
    public ResponseEntity<MessageResponse> regenerateReply(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @Valid @RequestBody GenerateReplyRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessageResult reply = replyUseCase.regenerateReply(
                userDetails.getUserId(), sessionId, request.branchId(), messageId);
        return ResponseEntity.status(HttpStatus.CREATED).body(MessageResponse.of(reply));
    }

    // 메시지 수정: 새 revision을 만들고 활성 revision을 바꾼다. 원문 revision은 보존된다.
    @PutMapping("/{messageId}")
    public ResponseEntity<MessageResponse> reviseMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @Valid @RequestBody ReviseMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessageResult revised = sendMessageUseCase.reviseMessage(
                userDetails.getUserId(), sessionId, messageId, request.content());
        return ResponseEntity.ok(MessageResponse.of(revised));
    }

    @GetMapping("/{messageId}")
    public ResponseEntity<MessageResponse> getMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(MessageResponse.of(
                sendMessageUseCase.getMessage(userDetails.getUserId(), sessionId, messageId)));
    }

    @GetMapping
    public ResponseEntity<MessageListResponse> listMessages(
            @PathVariable UUID sessionId,
            @RequestParam UUID branchId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        var messages = sendMessageUseCase.listBranchMessages(userDetails.getUserId(), sessionId, branchId).stream()
                .map(MessageResponse::of)
                .toList();
        return ResponseEntity.ok(MessageListResponse.of(messages));
    }
}
