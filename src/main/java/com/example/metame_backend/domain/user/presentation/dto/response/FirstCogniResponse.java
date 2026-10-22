package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.objective.domain.MirrorMonster;

import java.util.List;
import java.util.UUID;

/**
 * 온보딩으로 배정된 첫 코그니. 몬스터 정보에 이 사용자의 배정 근거(features)를 더한다.
 */
public record FirstCogniResponse(
        UUID monsterId,
        String monsterCode,
        String name,
        String description,
        String category,
        String iconUrl,
        List<String> features
) {
    public static FirstCogniResponse from(MirrorMonster monster, List<String> reasons) {
        Object firstStage = monster.getStageTitles() == null ? null : monster.getStageTitles().get("1");
        return new FirstCogniResponse(
                monster.getMonsterId(),
                monster.getMonsterCode().name(),
                firstStage == null ? null : firstStage.toString(),
                monster.getMonsterDescription(),
                monster.getCategory().name(),
                monster.getIconUrl(),
                reasons == null ? List.of() : reasons
        );
    }
}
