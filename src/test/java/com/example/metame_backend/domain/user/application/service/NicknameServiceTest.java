package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.CreateNicknameRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameListResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameResponse;
import com.example.metame_backend.domain.user.support.FakeNicknameRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NicknameService 단위 테스트")
class NicknameServiceTest {

    private FakeUserRepository userRepository;
    private FakeNicknameRepository nicknameRepository;
    private NicknameService nicknameService;

    private UUID targetUserId;
    private UUID creatorUserId;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        nicknameRepository = new FakeNicknameRepository();
        nicknameService = new NicknameService(nicknameRepository, userRepository);

        targetUserId = UUID.randomUUID();
        creatorUserId = UUID.randomUUID();
    }

    private void registerTargetUser() {
        userRepository.save(UserEntity.builder()
                .userId(targetUserId)
                .email("target@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(2000, 1, 1))
                .build());
    }

    @Nested
    @DisplayName("별명 생성")
    class CreateNickname {

        @Test
        @DisplayName("OTHERS 타입 별명을 다른 사용자가 생성할 수 있다")
        void others_createdByAnother_success() {
            registerTargetUser();
            UUID monsterId = UUID.randomUUID();
            CreateNicknameRequest request = new CreateNicknameRequest(NicknameType.OTHERS, monsterId, "항상 먼저 실행에 옮깁니다");

            NicknameResponse response = nicknameService.createNickname(targetUserId, creatorUserId, request);

            assertThat(response.nickname().monsterId()).isEqualTo(monsterId);
            assertThat(response.nickname().nicknameType()).isEqualTo("OTHERS");
        }

        @Test
        @DisplayName("SELF 타입은 본인만 생성할 수 있다")
        void self_createdBySelf_success() {
            registerTargetUser();
            CreateNicknameRequest request = new CreateNicknameRequest(NicknameType.SELF, UUID.randomUUID(), "스스로 탐구하는 사람");

            NicknameResponse response = nicknameService.createNickname(targetUserId, targetUserId, request);

            assertThat(response.nickname().nicknameType()).isEqualTo("SELF");
        }

        @Test
        @DisplayName("SELF 타입을 다른 사용자가 생성하면 FORBIDDEN 예외가 발생한다")
        void self_createdByOther_throwsForbidden() {
            registerTargetUser();
            CreateNicknameRequest request = new CreateNicknameRequest(NicknameType.SELF, UUID.randomUUID(), "스스로 탐구하는 사람");

            assertThatThrownBy(() -> nicknameService.createNickname(targetUserId, creatorUserId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }

        @Test
        @DisplayName("AI 타입은 API로 생성할 수 없고 FORBIDDEN 예외가 발생한다")
        void ai_throwsForbidden() {
            registerTargetUser();
            CreateNicknameRequest request = new CreateNicknameRequest(NicknameType.AI, UUID.randomUUID(), "AI가 생성함");

            assertThatThrownBy(() -> nicknameService.createNickname(targetUserId, creatorUserId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }

        @Test
        @DisplayName("존재하지 않는 사용자에게 별명 생성하면 USER_NOT_FOUND 예외가 발생한다")
        void targetNotFound_throwsUserNotFound() {
            CreateNicknameRequest request = new CreateNicknameRequest(NicknameType.OTHERS, UUID.randomUUID(), "이유");

            assertThatThrownBy(() -> nicknameService.createNickname(targetUserId, creatorUserId, request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("별명 목록 조회")
    class GetNicknames {

        private UUID monsterId;

        @BeforeEach
        void setUp() {
            registerTargetUser();
            monsterId = UUID.randomUUID();
            nicknameRepository.save(NicknameEntity.builder()
                    .userId(targetUserId).nicknameType(NicknameType.OTHERS)
                    .monsterId(monsterId).reason("항상 먼저 실행에 옮깁니다").createdBy(creatorUserId).build());
        }

        @Test
        @DisplayName("타입 필터 없이 전체 별명을 페이징 조회한다")
        void listAll_noTypeFilter() {
            NicknameListResponse response = nicknameService.getNicknames(targetUserId, null, 1, 10);

            assertThat(response.nicknames()).hasSize(1);
            assertThat(response.nicknames().get(0).monsterId()).isEqualTo(monsterId);
        }

        @Test
        @DisplayName("OTHERS 타입 필터로 조회하면 해당 타입만 반환된다")
        void listByType_othersFilter() {
            NicknameListResponse response = nicknameService.getNicknames(targetUserId, NicknameType.OTHERS, 1, 10);

            assertThat(response.nicknames()).hasSize(1);
            assertThat(response.nicknames().get(0).nicknameType()).isEqualTo("OTHERS");
        }

        @Test
        @DisplayName("SELF 타입 필터로 조회하면 빈 목록을 반환한다")
        void listByType_selfFilter_empty() {
            NicknameListResponse response = nicknameService.getNicknames(targetUserId, NicknameType.SELF, 1, 10);

            assertThat(response.nicknames()).isEmpty();
        }

        @Test
        @DisplayName("별명이 없는 사용자 조회 시 빈 목록을 반환한다")
        void listEmpty_forUserWithNoNicknames() {
            UUID otherUserId = UUID.randomUUID();

            NicknameListResponse response = nicknameService.getNicknames(otherUserId, null, 1, 10);

            assertThat(response.nicknames()).isEmpty();
        }
    }
}
