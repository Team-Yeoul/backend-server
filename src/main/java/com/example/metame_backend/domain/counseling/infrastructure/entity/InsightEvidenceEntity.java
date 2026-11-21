package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserStatementKind;

@Entity
@Table(name = "insight_evidences")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsightEvidenceEntity {

    @Id
    @Column(name = "evidence_id", columnDefinition = "uuid")
    private UUID evidenceId;

    @Column(name = "insight_id", nullable = false, columnDefinition = "uuid")
    private UUID insightId;

    // 근거의 출처는 USER 메시지 하나다 (§27, §30). 다른 출처 열은 쓰지 않는다.
    @Column(name = "message_id", columnDefinition = "uuid")
    private UUID messageId;

    @Column(name = "batch_id", columnDefinition = "uuid")
    private UUID batchId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EvidencePolarity polarity;

    @Column(name = "source_reliability", precision = 5, scale = 4)
    private BigDecimal sourceReliability;

    @Column(precision = 5, scale = 4)
    private BigDecimal explicitness;

    @Column(name = "independence_group_id", columnDefinition = "uuid")
    private UUID independenceGroupId;

    @Column(precision = 7, scale = 4)
    private BigDecimal weight;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // 사용자 진술 근거(§34)에만 값이 있다. 추론 근거는 null이다.
    @Enumerated(EnumType.STRING)
    @Column(name = "user_statement_kind", length = 30)
    private UserStatementKind userStatementKind;
}
