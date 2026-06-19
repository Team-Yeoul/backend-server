package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class KeywordCluster {

    private final String label;
    private final List<String> keywords;
    private final boolean positive;

    public boolean isEmpty() {
        return keywords == null || keywords.isEmpty();
    }
}
