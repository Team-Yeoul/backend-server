package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.Mood;
import com.example.metame_backend.domain.diary.domain.MoodRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "mood_records")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MoodRecordEntity {

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(name = "mood", nullable = false, length = 30)
    private Mood mood;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public MoodRecord toDomain() {
        return new MoodRecord(id.getUserId(), id.getMoodDate(), mood, updatedAt);
    }

    public static MoodRecordEntity fromDomain(MoodRecord record) {
        return MoodRecordEntity.builder()
                .id(new Key(record.userId(), record.date()))
                .mood(record.mood())
                .updatedAt(record.updatedAt())
                .build();
    }

    @Embeddable
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {

        @Column(name = "user_id", nullable = false)
        private UUID userId;

        @Column(name = "mood_date", nullable = false)
        private LocalDate moodDate;
    }
}
