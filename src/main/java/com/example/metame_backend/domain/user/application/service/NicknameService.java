package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.NicknameUseCase;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.repository.JpaNicknameRepository;
import com.example.metame_backend.domain.user.infrastructure.repository.JpaUserRepository;
import com.example.metame_backend.domain.user.presentation.dto.base.NicknameDto;
import com.example.metame_backend.domain.user.presentation.dto.request.CreateNicknameRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameListResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameResponse;
import com.example.metame_backend.global.dto.PageInfo;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NicknameService implements NicknameUseCase {

    private final JpaNicknameRepository nicknameRepository;
    private final JpaUserRepository userRepository;

    @Override
    @Transactional
    public NicknameResponse createNickname(UUID targetUserId, UUID createdByUserId, CreateNicknameRequest request) {
        if (!userRepository.existsById(targetUserId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (request.nicknameType() == NicknameType.AI) {
            throw new BusinessException(ErrorCode.FORBIDDEN,
                    "AI 유형 별명 생성은 서버 내부에서만 가능합니다.");
        }

        NicknameEntity nickname = request.toEntity(targetUserId, createdByUserId);
        NicknameEntity saved = nicknameRepository.save(nickname);

        log.info("Nickname created: nicknameId={}, targetUser={}, type={}",
                saved.getNicknameId(), targetUserId, request.nicknameType());

        return NicknameResponse.of(NicknameDto.from(saved));
    }

    @Override
    public NicknameListResponse getNicknames(UUID userId, NicknameType type, int page, int size) {
        PageRequest pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<NicknameEntity> nicknamePage;
        if (type != null) {
            nicknamePage = nicknameRepository.findByUserIdAndNicknameType(userId, type, pageable);
        } else {
            nicknamePage = nicknameRepository.findByUserId(userId, pageable);
        }

        List<NicknameDto> dtoList = nicknamePage.getContent().stream()
                .map(NicknameDto::from)
                .toList();

        return NicknameListResponse.of(PageInfo.from(nicknamePage), dtoList);
    }
}
