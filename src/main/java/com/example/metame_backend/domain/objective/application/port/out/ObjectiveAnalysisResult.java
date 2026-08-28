package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.MonsterCode;

import java.util.Map;

public record ObjectiveAnalysisResult(String objectiveFact, Map<MonsterCode, Integer> tagOccurrences) {
}
