package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.user.application.port.in.NicknameUseCase;
import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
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

    private final NicknameRepositoryPort nicknameRepository;
    private final UserRepositoryPort userRepository;
    private final MirrorMonsterRepositoryPort mirrorMonsterRepository;

    @Override
    @Transactional
    public NicknameResponse createNickname(UUID targetUserId, UUID createdByUserId, CreateNicknameRequest request) {
        if (!userRepository.existsById(targetUserId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (mirrorMonsterRepository.findById(request.monsterId()).isEmpty()) {
            throw new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND);
        }
        NicknameType type = request.nicknameType();
        if (!type.isManuallyCreatable()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "AI 유형 별명 생성은 서버 내부에서만 가능합니다.");
        }
        if (type.requiresSelfCreation() && !targetUserId.equals(createdByUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "SELF 유형 별명은 본인만 작성할 수 있습니다.");
        }

        Nickname nickname = request.toDomain(targetUserId, createdByUserId);
        Nickname saved = nicknameRepository.save(nickname);

        log.info("Nickname created: nicknameId={}, targetUser={}, type={}",
                saved.getNicknameId(), targetUserId, request.nicknameType());
        return NicknameResponse.of(NicknameDto.from(saved));
    }

    @Override
    public NicknameListResponse getNicknames(UUID userId, NicknameType type, int page, int size) {
        int safePage = Math.max(page - 1, 0);
        PageRequest pageable = PageRequest.of(safePage, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Nickname> nicknamePage = (type != null)
                ? nicknameRepository.findByUserIdAndNicknameType(userId, type, pageable)
                : nicknameRepository.findByUserId(userId, pageable);

        List<NicknameDto> dtoList = nicknamePage.getContent().stream()
                .map(NicknameDto::from)
                .toList();

        return NicknameListResponse.of(PageInfo.from(nicknamePage), dtoList);
    }
}
