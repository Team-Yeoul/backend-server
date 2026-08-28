package com.example.metame_backend.domain.objective.presentation.dto.response;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDetectionDto;
import com.example.metame_backend.domain.objective.presentation.dto.base.ObjectiveMirrorDto;

import java.util.List;

public record ObjectiveMirrorResponse(
        ObjectiveMirrorDto mirror,
        List<MirrorMonsterDetectionDto> unlockedMonsters
) {
    public static ObjectiveMirrorResponse of(ObjectiveMirror mirror, List<MirrorMonsterDetectionDto> unlockedMonsters) {
        return new ObjectiveMirrorResponse(ObjectiveMirrorDto.from(mirror), unlockedMonsters);
    }
}
