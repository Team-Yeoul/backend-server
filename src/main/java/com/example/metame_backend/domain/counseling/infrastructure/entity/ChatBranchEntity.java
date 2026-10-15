package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_branches")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatBranchEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID branchId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(columnDefinition = "uuid")
    private UUID parentBranchId;

    @Column(columnDefinition = "uuid")
    private UUID forkMessageId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static ChatBranchEntity fromDomain(ChatBranch domain) {
        return ChatBranchEntity.builder()
                .branchId(domain.getBranchId())
                .sessionId(domain.getSessionId())
                .parentBranchId(domain.getParentBranchId())
                .forkMessageId(domain.getForkMessageId())
                .createdAt(domain.getCreatedAt())
                .build();
    }

    public ChatBranch toDomain() {
        return ChatBranch.builder()
                .branchId(this.branchId)
                .sessionId(this.sessionId)
                .parentBranchId(this.parentBranchId)
                .forkMessageId(this.forkMessageId)
                .createdAt(this.createdAt)
                .build();
    }
}
