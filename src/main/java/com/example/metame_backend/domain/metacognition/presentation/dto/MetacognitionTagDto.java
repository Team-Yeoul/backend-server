package com.example.metame_backend.domain.metacognition.presentation.dto;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;

import java.util.List;

public record MetacognitionTagDto(
        MetacognitionLens lens,
        String lensName,
        int depth,
        String depthReason,
        List<String> evidenceSpans,
        boolean somaticTrigger,
        List<MetacognitionLens> conflictLenses,
        String tieBreakRule,
        double llmConfidence,
        Double calibratedConfidence,
        double importanceWeight,
        double reliabilityWeight,
        double psychologicalScore,
        double observedScore,
        boolean needsHumanReview
) {
    public static MetacognitionTagDto from(MetacognitionTag tag) {
        return new MetacognitionTagDto(
                tag.getLens(),
                tag.getLens().getDisplayName(),
                tag.getDepth(),
                tag.getDepthReason(),
                tag.getEvidenceSpans(),
                tag.isSomaticTrigger(),
                tag.getConflictLenses(),
                tag.getTieBreakRule(),
                tag.getLlmConfidence(),
                tag.getCalibratedConfidence(),
                tag.getImportanceWeight(),
                tag.getReliabilityWeight(),
                tag.getPsychologicalScore(),
                tag.getObservedScore(),
                tag.isNeedsHumanReview()
        );
    }
}
