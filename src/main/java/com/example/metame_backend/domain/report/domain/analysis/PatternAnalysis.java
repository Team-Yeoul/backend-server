package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PatternAnalysis {

    private final String patternType;
    private final String description;
    private final List<String> examples;

    public boolean hasPattern() {
        return description != null && !description.isBlank();
    }
}
