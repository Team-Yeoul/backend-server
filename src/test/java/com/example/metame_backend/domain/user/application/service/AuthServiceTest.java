package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService 단위 테스트")
class AuthServiceTest {

    @InjectMocks
    private AuthService authService;

    @Mock
    private UserRepositoryPort userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private EmailPort emailPort;

    private UUID testUserId;
    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testUser = UserEntity.builder()
                .userId(testUserId)
                .email("test@example.com")
                .passwordHash("hashedPassword")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(2000, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE)
                .build();
    }

    @Nested
    @DisplayName("회원가입 테스트")
    class SignUpTest {

        @Test
        @DisplayName("정상적인 회원가입 시 AuthResponse를 반환한다")
        void signUp_Success() {
            SignUpRequest request = new SignUpRequest(
                    "new@example.com",
                    "password123",
                    LocalDate.of(2000, 1, 1)
            );

            given(userRepository.existsByEmail(request.email())).willReturn(false);
            given(passwordEncoder.encode(request.password())).willReturn("hashedPassword");
            given(userRepository.save(any(UserEntity.class))).willReturn(testUser);
            given(jwtProvider.generateAccessToken(any(UUID.class), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any(UUID.class))).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            AuthResponse response = authService.signUp(request);

            assertThat(response.accessToken()).isEqualTo("accessToken");
            assertThat(response.refreshToken()).isEqualTo("refreshToken");
            verify(userRepository).save(any(UserEntity.class));
        }

        @Test
        @DisplayName("이미 존재하는 이메일로 가입 시 예외가 발생한다")
        void signUp_DuplicateEmail_ThrowsException() {
            SignUpRequest request = new SignUpRequest(
                    "existing@example.com",
                    "password123",
                    LocalDate.of(2000, 1, 1)
            );

            given(userRepository.existsByEmail(request.email())).willReturn(true);

            assertThatThrownBy(() -> authService.signUp(request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS));
        }

        @Test
        @DisplayName("만 14세 미만 사용자 가입 시 예외가 발생한다")
        void signUp_Underage_ThrowsException() {
            SignUpRequest request = new SignUpRequest(
                    "young@example.com",
                    "password123",
                    LocalDate.now().minusYears(13)
            );

            given(userRepository.existsByEmail(request.email())).willReturn(false);

            assertThatThrownBy(() -> authService.signUp(request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_UNDERAGE));
        }
    }

    @Nested
    @DisplayName("로그인 테스트")
    class LoginTest {

        @Test
        @DisplayName("올바른 자격 증명으로 로그인 시 토큰을 반환한다")
        void login_Success() {
            LoginRequest request = new LoginRequest("test@example.com", "password123");

            given(userRepository.findByEmail(request.email())).willReturn(Optional.of(testUser));
            given(passwordEncoder.matches(request.password(), testUser.getPasswordHash())).willReturn(true);
            given(jwtProvider.generateAccessToken(testUser.getUserId(), testUser.getRole().name()))
                    .willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(testUser.getUserId())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            AuthResponse response = authService.login(request);

            assertThat(response.accessToken()).isEqualTo("accessToken");
            assertThat(response.refreshToken()).isEqualTo("refreshToken");
            assertThat(response.userId()).isEqualTo(testUserId);
        }

        @Test
        @DisplayName("존재하지 않는 이메일로 로그인 시 예외가 발생한다")
        void login_UserNotFound_ThrowsException() {
            LoginRequest request = new LoginRequest("notfound@example.com", "password123");

            given(userRepository.findByEmail(request.email())).willReturn(Optional.empty());

            assertThatThrownBy(() -> authService.login(request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("잘못된 비밀번호로 로그인 시 예외가 발생한다")
        void login_WrongPassword_ThrowsException() {
            LoginRequest request = new LoginRequest("test@example.com", "wrongPassword");

            given(userRepository.findByEmail(request.email())).willReturn(Optional.of(testUser));
            given(passwordEncoder.matches(request.password(), testUser.getPasswordHash())).willReturn(false);

            assertThatThrownBy(() -> authService.login(request))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
        }
    }

    @Nested
    @DisplayName("로그아웃 테스트")
    class LogoutTest {

        @Test
        @DisplayName("로그아웃 시 Redis에서 리프레시 토큰이 삭제되고 액세스 토큰이 블랙리스트에 추가된다")
        void logout_Success() {
            String accessToken = "accessToken";
            given(jwtProvider.getRemainingExpiration(accessToken)).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            authService.logout(accessToken, testUserId);

            verify(redisTemplate).delete("RT:" + testUserId);
            verify(valueOperations).set(eq("BL:" + accessToken), eq("logout"), anyLong(), any());
        }
    }
}
