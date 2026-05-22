package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.presentation.dto.request.CreateNicknameRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameListResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameResponse;

import java.util.UUID;

/**
 * 별명 관련 유스케이스 (인바운드 포트)
 */
public interface NicknameUseCase {

    NicknameResponse createNickname(UUID targetUserId, UUID createdByUserId, CreateNicknameRequest request);

    NicknameListResponse getNicknames(UUID userId, NicknameType type, int page, int size);
}
