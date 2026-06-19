package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ReportProfile {

    private final double study;
    private final double work;
    private final double hobby;
    private final double relation;

    public boolean hasBalancedProfile() {
        double max = Math.max(Math.max(study, work), Math.max(hobby, relation));
        double min = Math.min(Math.min(study, work), Math.min(hobby, relation));
        return max - min <= 20.0;
    }

    public String dominantAxis() {
        if (study >= work && study >= hobby && study >= relation) {
            return "STUDY";
        }
        if (work >= study && work >= hobby && work >= relation) {
            return "WORK";
        }
        if (hobby >= study && hobby >= work && hobby >= relation) {
            return "HOBBY";
        }
        return "RELATION";
    }
}
