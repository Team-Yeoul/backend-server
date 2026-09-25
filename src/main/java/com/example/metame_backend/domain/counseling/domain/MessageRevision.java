package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class MessageRevision {
    private final UUID revisionId;
    private final UUID messageId;
    private final int revisionNo;
    private final String content;
    private final LocalDateTime createdAt;
}
