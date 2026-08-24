package com.example.metame_backend.domain.dictionary.presentation.dto.response;

import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDto;
import com.example.metame_backend.global.dto.PageInfo;
import org.springframework.data.domain.Page;

import java.util.List;

public record MonsterListResponse(
        PageInfo pageInfo,
        long totalCount,
        List<MirrorMonsterDto> monsters
) {
    public static MonsterListResponse of(Page<MirrorMonster> page) {
        List<MirrorMonsterDto> monsters = page.getContent().stream()
                .map(MirrorMonsterDto::from)
                .toList();
        return new MonsterListResponse(PageInfo.from(page), page.getTotalElements(), monsters);
    }
}
