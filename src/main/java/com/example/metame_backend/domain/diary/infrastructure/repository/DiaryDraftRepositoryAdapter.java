package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DiaryDraftRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DiaryDraft;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class DiaryDraftRepositoryAdapter implements DiaryDraftRepositoryPort {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;

    public Optional<DiaryDraft> find(UUID userId, boolean forUpdate) {
        return jdbc.sql("SELECT * FROM diary_drafts WHERE user_id=:user" + (forUpdate ? " FOR UPDATE" : ""))
                .param("user", userId).query((rs, row) -> {
                    try {
                        return new DiaryDraft(userId, mapper.readValue(rs.getString("content"), new TypeReference<>() {}),
                                rs.getLong("revision"), rs.getObject("updated_at", OffsetDateTime.class).toInstant());
                    } catch (Exception e) { throw new IllegalStateException("Invalid persisted draft", e); }
                }).optional();
    }

    public boolean save(DiaryDraft draft, long expectedRevision) {
        String content;
        try { content = mapper.writeValueAsString(draft.content()); }
        catch (Exception e) { throw new IllegalStateException("Cannot encode draft", e); }
        var sql = expectedRevision == 0
                ? "INSERT INTO diary_drafts(user_id, content, revision, updated_at) VALUES (:user,:content,:revision,:updated) ON CONFLICT DO NOTHING"
                : "UPDATE diary_drafts SET content=:content,revision=:revision,updated_at=:updated WHERE user_id=:user AND revision=:expected";
        var statement = jdbc.sql(sql).param("user", draft.userId()).param("content", content)
                .param("revision", draft.revision()).param("updated", draft.updatedAt().atOffset(ZoneOffset.UTC));
        if (expectedRevision != 0) statement.param("expected", expectedRevision);
        return statement.update() == 1;
    }

    public boolean delete(UUID userId, long expectedRevision) {
        return jdbc.sql("DELETE FROM diary_drafts WHERE user_id=:user AND revision=:revision")
                .param("user", userId).param("revision", expectedRevision).update() == 1;
    }
}
