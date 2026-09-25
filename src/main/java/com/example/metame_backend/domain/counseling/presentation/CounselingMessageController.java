package com.example.metame_backend.domain.counseling.presentation;

import com.example.metame_backend.domain.counseling.application.ChatMessageService;
import com.example.metame_backend.domain.counseling.domain.model.*;
import com.example.metame_backend.global.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/counseling-sessions/{sessionId}/messages")
@RequiredArgsConstructor
public class CounselingMessageController {
    private final ChatMessageService chatMessageService;

    @PostMapping
    public ResponseEntity<CreateMessageResponse> createMessage(
            @PathVariable UUID sessionId,
            @RequestBody CreateMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessage message = chatMessageService.createMessage(
                sessionId,
                request.getBranchId(),
                ChatRole.valueOf(request.getRole()),
                request.getContent()
        );
        return ResponseEntity.ok(new CreateMessageResponse(message.getMessageId(), message.getRole().toString()));
    }

    @GetMapping
    public ResponseEntity<List<MessageListResponse>> getMessages(
            @PathVariable UUID sessionId,
            @RequestParam UUID branchId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<ChatMessage> messages = chatMessageService.getMessagesByBranch(branchId);
        List<MessageListResponse> responses = messages.stream()
                .map(m -> {
                    MessageRevision revision = chatMessageService.getActiveRevision(m.getMessageId());
                    MessageGeneration generation = chatMessageService.getSelectedGeneration(m.getMessageId());
                    return new MessageListResponse(
                            m.getMessageId(),
                            m.getRole().toString(),
                            revision != null ? revision.getContent() : null,
                            generation != null ? generation.getContent() : null,
                            m.getCreatedAt()
                    );
                })
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{messageId}")
    public ResponseEntity<MessageDetailResponse> getMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatMessage message = chatMessageService.getMessage(messageId);
        MessageRevision revision = chatMessageService.getActiveRevision(messageId);
        MessageGeneration generation = chatMessageService.getSelectedGeneration(messageId);

        return ResponseEntity.ok(new MessageDetailResponse(
                message.getMessageId(),
                message.getRole().toString(),
                revision != null ? revision.getContent() : null,
                generation != null ? generation.getContent() : null,
                message.getCreatedAt()
        ));
    }

    @PutMapping("/{messageId}")
    public ResponseEntity<Void> reviseMessage(
            @PathVariable UUID sessionId,
            @PathVariable UUID messageId,
            @RequestBody ReviseMessageRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        chatMessageService.reviseMessage(messageId, request.getContent());
        return ResponseEntity.noContent().build();
    }

    // DTOs
    public static class CreateMessageRequest {
        private UUID branchId;
        private String role;
        private String content;

        public CreateMessageRequest() {}

        public UUID getBranchId() {
            return branchId;
        }

        public void setBranchId(UUID branchId) {
            this.branchId = branchId;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }
    }

    public static class CreateMessageResponse {
        private UUID messageId;
        private String role;

        public CreateMessageResponse(UUID messageId, String role) {
            this.messageId = messageId;
            this.role = role;
        }

        public UUID getMessageId() {
            return messageId;
        }

        public String getRole() {
            return role;
        }
    }

    public static class MessageListResponse {
        private UUID messageId;
        private String role;
        private String userContent;
        private String assistantContent;
        private java.time.LocalDateTime createdAt;

        public MessageListResponse(UUID messageId, String role, String userContent, String assistantContent,
                                   java.time.LocalDateTime createdAt) {
            this.messageId = messageId;
            this.role = role;
            this.userContent = userContent;
            this.assistantContent = assistantContent;
            this.createdAt = createdAt;
        }

        public UUID getMessageId() {
            return messageId;
        }

        public String getRole() {
            return role;
        }

        public String getUserContent() {
            return userContent;
        }

        public String getAssistantContent() {
            return assistantContent;
        }

        public java.time.LocalDateTime getCreatedAt() {
            return createdAt;
        }
    }

    public static class MessageDetailResponse {
        private UUID messageId;
        private String role;
        private String userContent;
        private String assistantContent;
        private java.time.LocalDateTime createdAt;

        public MessageDetailResponse(UUID messageId, String role, String userContent, String assistantContent,
                                    java.time.LocalDateTime createdAt) {
            this.messageId = messageId;
            this.role = role;
            this.userContent = userContent;
            this.assistantContent = assistantContent;
            this.createdAt = createdAt;
        }

        public UUID getMessageId() {
            return messageId;
        }

        public String getRole() {
            return role;
        }

        public String getUserContent() {
            return userContent;
        }

        public String getAssistantContent() {
            return assistantContent;
        }

        public java.time.LocalDateTime getCreatedAt() {
            return createdAt;
        }
    }

    public static class ReviseMessageRequest {
        private String content;

        public ReviseMessageRequest() {}

        public ReviseMessageRequest(String content) {
            this.content = content;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }
    }
}
