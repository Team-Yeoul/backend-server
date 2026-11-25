package com.example.metame_backend.domain.dictionary.application.service;

import com.example.metame_backend.domain.dictionary.domain.MonsterSortType;
import com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDto;
import com.example.metame_backend.domain.dictionary.presentation.dto.base.UserMonsterDto;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.MonsterListResponse;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.UserMonsterListResponse;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DictionaryService 단위 테스트")
class DictionaryServiceTest {

    private FakeMirrorMonsterRepository mirrorMonsterRepository;
    private FakeUserMonsterRepository userMonsterRepository;
    private DictionaryService service;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mirrorMonsterRepository = new FakeMirrorMonsterRepository();
        userMonsterRepository = new FakeUserMonsterRepository(mirrorMonsterRepository);
        service = new DictionaryService(mirrorMonsterRepository, userMonsterRepository);
    }

    private UserMonster savedUserMonster(UUID monsterId, long count, MonsterRarity rarity) {
        return userMonsterRepository.save(UserMonster.builder()
                .userId(userId)
                .monsterId(monsterId)
                .monsterCount(count)
                .titleStage((short) 1)
                .effectiveRarity(rarity.name())
                .build());
    }

    private MirrorMonster savedMonster(MonsterCode code, MonsterCategory category, MonsterRarity rarity) {
        return mirrorMonsterRepository.save(MirrorMonster.builder()
                .monsterCode(code)
                .monsterDescription("desc")
                .category(category)
                .awarenessLevel((short) 1)
                .activeness((short) 1)
                .universality((short) 1)
                .maturity((short) 1)
                .baseRarityScore((short) 10)
                .baseRarity(rarity)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of(code.name()), "min_count", 1))
                .iconUrl("https://cdn.example.com/" + code.name() + ".png")
                .build());
    }

    private MirrorMonster savedIconlessMonster(MonsterCode code) {
        MirrorMonster monster = savedMonster(code, MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
        return mirrorMonsterRepository.save(monster.toBuilder().iconUrl(" ").build());
    }

    @Nested
    @DisplayName("마스터 도감 목록 조회")
    class ListMirrorMonsters {

        @Test
        @DisplayName("등록된 몬스터가 하나도 없으면 빈 목록을 반환한다")
        void empty_returnsEmptyList() {
            MonsterListResponse response = service.listMirrorMonsters(1, 20);

            assertThat(response.monsters()).isEmpty();
            assertThat(response.totalCount()).isEqualTo(0);
            assertThat(response.pageInfo().totalElements()).isEqualTo(0);
        }

        @Test
        @DisplayName("페이지 단위로 조회된다")
        void success() {
            MonsterCode[] codes = MonsterCode.values();
            for (int i = 0; i < 3; i++) {
                savedMonster(codes[i], MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            }

            MonsterListResponse response = service.listMirrorMonsters(1, 2);

            assertThat(response.monsters()).hasSize(2);
            assertThat(response.totalCount()).isEqualTo(3);
            assertThat(response.pageInfo().totalPages()).isEqualTo(2);
        }

        @Test
        @DisplayName("아이콘 이미지가 없는 몬스터는 목록과 전체 개수에서 빠진다")
        void monsterWithoutIcon_isHidden() {
            MonsterCode[] codes = MonsterCode.values();
            MirrorMonster first = savedMonster(codes[0], MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            MirrorMonster iconless = savedIconlessMonster(codes[1]);
            MirrorMonster third = savedMonster(codes[2], MonsterCategory.COGNITIVE, MonsterRarity.COMMON);

            MonsterListResponse response = service.listMirrorMonsters(1, 20);

            assertThat(response.monsters()).extracting(MirrorMonsterDto::monsterId)
                    .containsExactlyInAnyOrder(first.getMonsterId(), third.getMonsterId())
                    .doesNotContain(iconless.getMonsterId());
            assertThat(response.totalCount()).isEqualTo(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("내 컬렉션 조회")
    class ListMyMonsters {

        @Test
        @DisplayName("보유한 몬스터가 하나도 없으면 빈 목록을 반환한다")
        void empty_returnsEmptyList() {
            UserMonsterListResponse response =
                    service.listMyMonsters(userId, 1, 20, null, MonsterSortType.RECENT);

            assertThat(response.monsters()).isEmpty();
            assertThat(response.pageInfo().totalElements()).isEqualTo(0);
        }

        @Test
        @DisplayName("카테고리로 필터링된다")
        void filtersByCategory() {
            MirrorMonster cognitive = savedMonster(MonsterCode.EXTERNAL_BLAME, MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            MirrorMonster emotional = savedMonster(MonsterCode.EMOTION_SURGE, MonsterCategory.EMOTIONAL, MonsterRarity.COMMON);
            savedUserMonster(cognitive.getMonsterId(), 1, MonsterRarity.COMMON);
            savedUserMonster(emotional.getMonsterId(), 1, MonsterRarity.COMMON);

            UserMonsterListResponse response =
                    service.listMyMonsters(userId, 1, 20, MonsterCategory.COGNITIVE, MonsterSortType.RECENT);

            assertThat(response.monsters()).hasSize(1);
            assertThat(response.monsters().get(0).monsterId()).isEqualTo(cognitive.getMonsterId());
        }

        @Test
        @DisplayName("COUNT_DESC 정렬 시 개수가 많은 순으로 반환된다")
        void sortsByCountDesc() {
            MirrorMonster a = savedMonster(MonsterCode.EXTERNAL_BLAME, MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            MirrorMonster b = savedMonster(MonsterCode.SELF_BLAME, MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            userMonsterRepository.save(UserMonster.builder()
                    .userId(userId).monsterId(a.getMonsterId())
                    .monsterCount(1).titleStage((short) 1).effectiveRarity("COMMON").build());
            userMonsterRepository.save(UserMonster.builder()
                    .userId(userId).monsterId(b.getMonsterId())
                    .monsterCount(5).titleStage((short) 1).effectiveRarity("COMMON").build());

            UserMonsterListResponse response = service.listMyMonsters(userId, 1, 20, null, MonsterSortType.COUNT_DESC);

            assertThat(response.monsters().get(0).monsterId()).isEqualTo(b.getMonsterId());
            assertThat(response.monsters().get(1).monsterId()).isEqualTo(a.getMonsterId());
        }

        @Test
        @DisplayName("RARITY_DESC 정렬 시 희귀도가 높은 순으로 반환된다")
        void sortsByRarityDesc() {
            MirrorMonster common = savedMonster(MonsterCode.EXTERNAL_BLAME, MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            MirrorMonster legendary = savedMonster(MonsterCode.SELF_BLAME, MonsterCategory.COGNITIVE, MonsterRarity.LEGENDARY);
            savedUserMonster(common.getMonsterId(), 1, MonsterRarity.COMMON);
            savedUserMonster(legendary.getMonsterId(), 1, MonsterRarity.LEGENDARY);

            UserMonsterListResponse response = service.listMyMonsters(userId, 1, 20, null, MonsterSortType.RARITY_DESC);

            assertThat(response.monsters().get(0).monsterId()).isEqualTo(legendary.getMonsterId());
        }

        @Test
        @DisplayName("페이지네이션이 적용된다")
        void paginates() {
            MonsterCode[] codes = MonsterCode.values();
            for (int i = 0; i < 3; i++) {
                MirrorMonster monster = savedMonster(codes[i], MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
                savedUserMonster(monster.getMonsterId(), 1, MonsterRarity.COMMON);
            }

            UserMonsterListResponse response = service.listMyMonsters(userId, 1, 2, null, MonsterSortType.RECENT);

            assertThat(response.monsters()).hasSize(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(3);
            assertThat(response.totalCount()).isEqualTo(3);
        }

        @Test
        @DisplayName("이미 잡은 몬스터라도 아이콘 이미지가 없으면 목록과 전체 개수에서 빠진다")
        void capturedMonsterWithoutIcon_isHidden() {
            MonsterCode[] codes = MonsterCode.values();
            MirrorMonster withIcon = savedMonster(codes[0], MonsterCategory.COGNITIVE, MonsterRarity.COMMON);
            MirrorMonster iconless = savedIconlessMonster(codes[1]);
            savedUserMonster(withIcon.getMonsterId(), 1, MonsterRarity.COMMON);
            savedUserMonster(iconless.getMonsterId(), 3, MonsterRarity.COMMON);

            UserMonsterListResponse response = service.listMyMonsters(userId, 1, 20, null, MonsterSortType.COUNT_DESC);

            assertThat(response.monsters()).extracting(UserMonsterDto::monsterId)
                    .containsExactly(withIcon.getMonsterId());
            assertThat(response.totalCount()).isEqualTo(1);
            assertThat(response.pageInfo().totalElements()).isEqualTo(1);
        }
    }
}
