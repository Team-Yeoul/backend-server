package com.example.metame_backend.domain.dictionary.application.service;

import com.example.metame_backend.domain.dictionary.application.port.in.DictionaryUseCase;
import com.example.metame_backend.domain.dictionary.domain.MonsterSortType;
import com.example.metame_backend.domain.dictionary.presentation.dto.base.UserMonsterDto;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.MonsterListResponse;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.UserMonsterListResponse;
import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.out.UserMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.global.dto.PageInfo;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DictionaryService implements DictionaryUseCase {

    private final MirrorMonsterRepositoryPort mirrorMonsterRepository;
    private final UserMonsterRepositoryPort userMonsterRepository;

    @Override
    public MonsterListResponse listMirrorMonsters(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<MirrorMonster> result = mirrorMonsterRepository.findAll(PageRequest.of(safePage - 1, safeSize));
        return MonsterListResponse.of(result);
    }

    @Override
    public UserMonsterListResponse listMyMonsters(
            UUID userId, int page, int size, MonsterCategory category, MonsterSortType sort) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        MonsterSortType sortType = sort != null ? sort : MonsterSortType.RARITY_DESC;

        List<UserMonster> sorted = sortUserMonsters(
                userMonsterRepository.findAllByUserId(userId, category), sortType);

        int fromIndex = Math.min((safePage - 1) * safeSize, sorted.size());
        int toIndex = Math.min(fromIndex + safeSize, sorted.size());
        List<UserMonster> pageContent = sorted.subList(fromIndex, toIndex);

        List<UserMonsterDto> monsters = pageContent.stream()
                .map(userMonster -> UserMonsterDto.of(userMonster, findMonster(userMonster.getMonsterId())))
                .toList();

        Page<UserMonster> page0 = new PageImpl<>(pageContent, PageRequest.of(safePage - 1, safeSize), sorted.size());
        return new UserMonsterListResponse(PageInfo.from(page0), page0.getTotalElements(), monsters);
    }

    private List<UserMonster> sortUserMonsters(List<UserMonster> monsters, MonsterSortType sortType) {
        Comparator<UserMonster> comparator = switch (sortType) {
            case COUNT_DESC -> Comparator.comparingLong(UserMonster::getMonsterCount).reversed();
            // user_monster_id는 UUIDv7이라 생성 순서로 정렬 가능 — 별도 타임스탬프 컬럼이 없어 이걸로 대체
            case RECENT -> Comparator.comparing(UserMonster::getUserMonsterId).reversed();
            case RARITY_DESC -> Comparator.comparingInt(
                    (UserMonster monster) -> MonsterRarity.valueOf(monster.getEffectiveRarity()).ordinal()).reversed();
        };
        return monsters.stream().sorted(comparator).toList();
    }

    private MirrorMonster findMonster(UUID monsterId) {
        return mirrorMonsterRepository.findById(monsterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND));
    }
}
