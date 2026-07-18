package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 별명 도메인 모델.
 * <p>
 * 3개의 거울(내가 본 나, AI가 본 나, 타인이 본 나) 개념을 구현한다.
 */
@Getter
@Builder
public class Nickname {

    private final UUID nicknameId;
    private final UUID userId;           // 별명을 받은 사용자
    private final NicknameType nicknameType; // SELF, AI, OTHERS
    private final UUID monsterId;        // 도감에서 선택한 칭호(몬스터) ID — MIRROR_MONSTERS 참조, 자유 텍스트 아님
    private final String reason;         // 별명 이유
    private final UUID createdBy;        // 작성자 (AI 생성 시 null)
    private final LocalDateTime createdAt;

    /**
     * AI가 생성한 별명인지 확인한다.
     */
    public boolean isAiGenerated() {
        return nicknameType == NicknameType.AI;
    }

    /**
     * 자기 자신이 붙인 별명인지 확인한다.
     */
    public boolean isSelfAssigned() {
        return nicknameType == NicknameType.SELF;
    }

    /**
     * 타인이 붙여준 별명인지 확인한다.
     */
    public boolean isFromOthers() {
        return nicknameType == NicknameType.OTHERS;
    }
}
