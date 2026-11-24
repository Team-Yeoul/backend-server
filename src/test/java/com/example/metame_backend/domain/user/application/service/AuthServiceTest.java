package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort;
import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort.GoogleIdentity;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetConfirmRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetVerifyRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.domain.user.support.CapturingEmailPort;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import com.example.metame_backend.global.security.RedisKeyConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService 단위 테스트")
class AuthServiceTest {

    // 외부 경계(JWT, Redis)만 mock — 저장소와 이메일은 fake/real 사용
    @Mock private JwtProvider jwtProvider;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private GoogleIdTokenVerifierPort googleIdTokenVerifier;
    @Mock private com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort notificationSettingsRepository;
    @Mock private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;

    @SuppressWarnings("deprecation")
    private final PasswordEncoder passwordEncoder = NoOpPasswordEncoder.getInstance();
    private FakeUserRepository userRepository;
    private CapturingEmailPort emailPort;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        emailPort = new CapturingEmailPort();
        authService = new AuthService(userRepository, passwordEncoder, jwtProvider, redisTemplate, emailPort,
                googleIdTokenVerifier, consentUseCase, notificationSettingsRepository);
    }

    private User savedUser(String email, String password) {
        User user = User.builder()
                .userId(UUID.randomUUID())
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(UserRole.USER)
                .birthDate(LocalDate.of(2000, 1, 1))
                .build();
        return userRepository.save(user);
    }

    @Nested
    @DisplayName("회원가입")
    class SignUp {

        @Test
        @DisplayName("정상 가입 시 accessToken, refreshToken이 반환된다")
        void success() {
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            AuthResponse response = authService.signUp(
                    new SignUpRequest("new@example.com", "password123", LocalDate.of(2000, 1, 1)));

            assertThat(response.accessToken()).isEqualTo("accessToken");
            assertThat(response.refreshToken()).isEqualTo("refreshToken");
            User saved = userRepository.findByEmail("new@example.com").orElseThrow();
            assertThat(saved.getUsername()).isNotBlank();
        }

        @Test
        @DisplayName("중복 이메일이면 AUTH_EMAIL_ALREADY_EXISTS 예외가 발생한다")
        void duplicateEmail_throwsException() {
            savedUser("existing@example.com", "password123");

            assertThatThrownBy(() -> authService.signUp(
                    new SignUpRequest("existing@example.com", "password123", LocalDate.of(2000, 1, 1))))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS));
        }

        @Test
        @DisplayName("만 14세 미만이면 USER_UNDERAGE 예외가 발생한다")
        void underage_throwsException() {
            assertThatThrownBy(() -> authService.signUp(
                    new SignUpRequest("young@example.com", "password123", LocalDate.now().minusYears(13))))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_UNDERAGE));
        }
    }

    @Nested
    @DisplayName("로그인")
    class Login {

        @Test
        @DisplayName("올바른 자격증명이면 토큰을 반환한다")
        void success() {
            User user = savedUser("test@example.com", "password123");

            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            AuthResponse response = authService.login(new LoginRequest("test@example.com", "password123"));

            assertThat(response.accessToken()).isEqualTo("accessToken");
            assertThat(response.userId()).isEqualTo(user.getUserId());
        }

        @Test
        @DisplayName("존재하지 않는 이메일이면 AUTH_INVALID_CREDENTIALS 예외가 발생한다")
        void userNotFound_throwsException() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            assertThatThrownBy(() -> authService.login(new LoginRequest("notfound@example.com", "password123")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("비밀번호가 틀리면 AUTH_INVALID_CREDENTIALS 예외가 발생한다")
        void wrongPassword_throwsException() {
            savedUser("test@example.com", "password123");
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            assertThatThrownBy(() -> authService.login(new LoginRequest("test@example.com", "wrongPassword")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("5회 연속 실패하면 잠금되어 TOO_MANY_REQUESTS 예외가 발생한다")
        void tooManyFailures_locksOut() {
            savedUser("test@example.com", "password123");
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.LOGIN_FAIL_PREFIX + "test@example.com"))
                    .willReturn("5");

            assertThatThrownBy(() -> authService.login(new LoginRequest("test@example.com", "password123")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
        }

        @Test
        @DisplayName("로그인 실패 시 실패 카운터가 증가하고, 최초 실패 시 만료시간이 설정된다")
        void wrongPassword_incrementsFailureCounter() {
            savedUser("test@example.com", "password123");
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.increment(RedisKeyConstants.LOGIN_FAIL_PREFIX + "test@example.com"))
                    .willReturn(1L);

            assertThatThrownBy(() -> authService.login(new LoginRequest("test@example.com", "wrongPassword")))
                    .isInstanceOf(BusinessException.class);

            verify(redisTemplate).expire(
                    RedisKeyConstants.LOGIN_FAIL_PREFIX + "test@example.com", 15, java.util.concurrent.TimeUnit.MINUTES);
        }

        @Test
        @DisplayName("로그인 성공 시 실패 카운터를 삭제한다")
        void success_clearsFailureCounter() {
            savedUser("test@example.com", "password123");
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            authService.login(new LoginRequest("test@example.com", "password123"));

            verify(redisTemplate).delete(RedisKeyConstants.LOGIN_FAIL_PREFIX + "test@example.com");
        }
    }

    @Nested
    @DisplayName("토큰 재발급")
    class RefreshToken {

        @Test
        @DisplayName("유효한 refresh token이면 새 토큰 쌍을 반환한다")
        void success() {
            UUID userId = UUID.randomUUID();
            User user = User.builder()
                    .userId(userId).email("test@example.com").passwordHash("hash")
                    .role(UserRole.USER).birthDate(LocalDate.of(2000, 1, 1)).build();
            userRepository.save(user);

            String oldRefreshToken = "validRefreshToken";
            given(jwtProvider.validateToken(oldRefreshToken)).willReturn(true);
            given(jwtProvider.isRefreshToken(oldRefreshToken)).willReturn(true);
            given(jwtProvider.getUserIdFromToken(oldRefreshToken)).willReturn(userId);
            // 저장된 토큰과 일치하면 원자적 교체가 성공한다(스크립트 반환값 1)
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId)).willReturn(oldRefreshToken);
            given(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any())).willReturn(1L);
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("newAccessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("newRefreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);

            AuthResponse response = authService.refreshToken(oldRefreshToken);

            assertThat(response.accessToken()).isEqualTo("newAccessToken");
            assertThat(response.refreshToken()).isEqualTo("newRefreshToken");
        }

        @Test
        @DisplayName("유효하지 않은 토큰이면 AUTH_REFRESH_TOKEN_INVALID 예외가 발생한다")
        void invalidToken_throwsException() {
            given(jwtProvider.validateToken("badToken")).willReturn(false);

            assertThatThrownBy(() -> authService.refreshToken("badToken"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_REFRESH_TOKEN_INVALID));
        }

        @Test
        @DisplayName("access token을 refresh token으로 사용하면 AUTH_REFRESH_TOKEN_INVALID 예외가 발생한다")
        void accessTokenUsedAsRefresh_throwsException() {
            String accessToken = "accessToken";
            given(jwtProvider.validateToken(accessToken)).willReturn(true);
            given(jwtProvider.isRefreshToken(accessToken)).willReturn(false);

            assertThatThrownBy(() -> authService.refreshToken(accessToken))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_REFRESH_TOKEN_INVALID));
        }

        @Test
        @DisplayName("Redis에 저장된 토큰과 다르면 AUTH_REFRESH_TOKEN_INVALID 예외가 발생한다")
        void mismatchedToken_throwsException() {
            UUID userId = UUID.randomUUID();
            String refreshToken = "refreshToken";

            given(jwtProvider.validateToken(refreshToken)).willReturn(true);
            given(jwtProvider.isRefreshToken(refreshToken)).willReturn(true);
            given(jwtProvider.getUserIdFromToken(refreshToken)).willReturn(userId);
            // 저장된 값이 다르면 사용자 조회와 교체 모두 일어나지 않는다(비변경 확인에서 거절)
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId)).willReturn("differentToken");

            assertThatThrownBy(() -> authService.refreshToken(refreshToken))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_REFRESH_TOKEN_INVALID));
        }
    }

    @Nested
    @DisplayName("비밀번호 재설정 요청")
    class RequestPasswordReset {

        @Test
        @DisplayName("존재하는 이메일이면 이메일을 발송한다")
        void existingEmail_sendsEmail() {
            savedUser("test@example.com", "password123");
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any())).willReturn(true);

            authService.requestPasswordReset(new PasswordResetRequest("test@example.com"));

            assertThat(emailPort.wasCalledWith("test@example.com")).isTrue();
        }

        @Test
        @DisplayName("존재하지 않는 이메일이면 이메일을 발송하지 않는다 (User Enumeration 방지)")
        void nonExistentEmail_doesNotSendEmail() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any())).willReturn(true);

            authService.requestPasswordReset(new PasswordResetRequest("unknown@example.com"));

            assertThat(emailPort.wasCalled()).isFalse();
        }

        @Test
        @DisplayName("쿨다운 시간 내 재요청하면 TOO_MANY_REQUESTS 예외가 발생한다 (계정 존재 여부 무관)")
        void withinCooldown_throwsException() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.setIfAbsent(
                    eq(RedisKeyConstants.PASSWORD_RESET_REQUEST_PREFIX + "unknown@example.com"),
                    anyString(), anyLong(), any()))
                    .willReturn(false);

            assertThatThrownBy(() -> authService.requestPasswordReset(new PasswordResetRequest("unknown@example.com")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
            assertThat(emailPort.wasCalled()).isFalse();
        }
    }

    @Nested
    @DisplayName("비밀번호 재설정 확인")
    class ConfirmPasswordReset {

        @Test
        @DisplayName("올바른 OTP면 비밀번호를 변경하고 Redis 키를 삭제한다")
        void correctOtp_resetsPassword() {
            User user = savedUser("test@example.com", "oldPassword");

            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");

            authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "123456", "newPassword123!"));

            String newHash = userRepository.findByEmail("test@example.com").get().getPasswordHash();
            assertThat(passwordEncoder.matches("newPassword123!", newHash)).isTrue();
            verify(redisTemplate).delete(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com");
        }

        @Test
        @DisplayName("비밀번호 재설정에 성공하면 기존 Refresh Token을 삭제해 세션을 무효화한다")
        void correctOtp_revokesRefreshToken() {
            User user = savedUser("test@example.com", "oldPassword");

            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");

            authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "123456", "newPassword123!"));

            verify(redisTemplate).delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId());
        }

        @Test
        @DisplayName("OTP가 없거나 틀리면 AUTH_PASSWORD_RESET_TOKEN_INVALID 예외가 발생한다")
        void wrongOtp_throwsException() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");

            assertThatThrownBy(() -> authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "999999", "newPassword123!")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID));
        }

        @Test
        @DisplayName("만료된 OTP(Redis에 없음)이면 AUTH_PASSWORD_RESET_TOKEN_INVALID 예외가 발생한다")
        void expiredOtp_throwsException() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn(null);

            assertThatThrownBy(() -> authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "123456", "newPassword123!")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID));
        }

        @Test
        @DisplayName("시도 횟수가 5회를 초과하면 OTP를 무효화하고 TOO_MANY_REQUESTS 예외가 발생한다")
        void tooManyAttempts_invalidatesOtpAndThrows() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.increment(RedisKeyConstants.PASSWORD_RESET_ATTEMPT_PREFIX + "test@example.com"))
                    .willReturn(6L);

            assertThatThrownBy(() -> authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "123456", "newPassword123!")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));

            verify(redisTemplate).delete(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com");
        }
    }

    @Nested
    @DisplayName("비밀번호 재설정 인증번호 확인")
    class VerifyPasswordReset {

        @Test
        @DisplayName("맞는 인증번호면 통과하고, 코드를 사용 처리하지 않아 confirm에서 다시 쓸 수 있다")
        void correctCode_passesWithoutConsumingOtp() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");

            authService.verifyPasswordResetCode(new PasswordResetVerifyRequest("test@example.com", "123456"));

            verify(redisTemplate, org.mockito.Mockito.never())
                    .delete(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com");
        }

        @Test
        @DisplayName("틀린 인증번호면 AUTH_PASSWORD_RESET_TOKEN_INVALID")
        void wrongCode_throws() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");

            assertThatThrownBy(() -> authService.verifyPasswordResetCode(
                    new PasswordResetVerifyRequest("test@example.com", "999999")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID));
        }

        @Test
        @DisplayName("시도 횟수를 넘으면 인증번호를 무효화하고 TOO_MANY_REQUESTS")
        void tooManyAttempts_invalidatesOtp() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.increment(RedisKeyConstants.PASSWORD_RESET_ATTEMPT_PREFIX + "test@example.com"))
                    .willReturn(6L);

            assertThatThrownBy(() -> authService.verifyPasswordResetCode(
                    new PasswordResetVerifyRequest("test@example.com", "123456")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
            verify(redisTemplate).delete(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com");
        }

        @Test
        @DisplayName("틀린 확인 4번 뒤의 맞는 확인은 횟수를 쓰지 않아, 같은 코드로 confirm이 통과한다")
        void successfulChecksDoNotConsumeAttempts() {
            savedUser("test@example.com", "oldPassword");
            String attemptKey = RedisKeyConstants.PASSWORD_RESET_ATTEMPT_PREFIX + "test@example.com";
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.PASSWORD_RESET_PREFIX + "test@example.com")).willReturn("123456");
            given(valueOperations.increment(attemptKey)).willReturn(1L, 2L, 3L, 4L, 5L);
            given(redisTemplate.execute(org.mockito.ArgumentMatchers.any(org.springframework.data.redis.core.script.RedisScript.class),
                    org.mockito.ArgumentMatchers.anyList())).willReturn(4L);

            for (int i = 0; i < 4; i++) {
                assertThatThrownBy(() -> authService.verifyPasswordResetCode(
                        new PasswordResetVerifyRequest("test@example.com", "000000")))
                        .isInstanceOf(BusinessException.class);
            }
            authService.verifyPasswordResetCode(new PasswordResetVerifyRequest("test@example.com", "123456"));
            authService.confirmPasswordReset(
                    new PasswordResetConfirmRequest("test@example.com", "123456", "newPassword123!"));

            verify(redisTemplate, org.mockito.Mockito.times(2)).execute(
                    org.mockito.ArgumentMatchers.any(org.springframework.data.redis.core.script.RedisScript.class),
                    org.mockito.ArgumentMatchers.anyList());
        }
    }

    @Nested
    @DisplayName("Google 로그인")
    class GoogleLogin {

        private void stubTokens() {
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
        }

        @Test
        @DisplayName("처음 보는 Google 계정이면 자동 가입하고 생년월일 없이 저장한다")
        void newGoogleUser_signsUp() {
            stubTokens();
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-1", "new@gmail.com", "홍길동"));

            AuthResponse response = authService.googleLogin("idToken");

            User saved = userRepository.findByEmail("new@gmail.com").orElseThrow();
            assertThat(saved.getGoogleSub()).isEqualTo("google-sub-1");
            assertThat(saved.getUsername()).isEqualTo("홍길동");
            assertThat(saved.getPasswordHash()).isNull();
            assertThat(saved.getBirthDate()).isNull();
            assertThat(response.accessToken()).isEqualTo("accessToken");
            assertThat(response.userId()).isEqualTo(saved.getUserId());
        }

        @Test
        @DisplayName("이미 연결된 Google 계정이면 기존 사용자로 로그인한다")
        void knownGoogleSub_loginsExistingUser() {
            stubTokens();
            User existing = userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("linked@gmail.com").googleSub("google-sub-2")
                    .role(UserRole.USER).build());
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-2", "linked@gmail.com", null));

            AuthResponse response = authService.googleLogin("idToken");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
            assertThat(userRepository.findByEmail("linked@gmail.com").orElseThrow().getUserId())
                    .isEqualTo(existing.getUserId());
        }

        @Test
        @DisplayName("같은 이메일의 비밀번호 가입 계정이 있으면 자동 연결하지 않고 AUTH_GOOGLE_LINK_REJECTED로 비밀번호 확인을 요구한다")
        void existingPasswordAccount_rejectsGoogleLink() {
            // 사전 가입 공격 방어: 비밀번호 계정에는 Google 로그인을 연결하지 않는다 (토큰은 발급되지 않아야 함)
            User existing = savedUser("member@gmail.com", "password123");
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-3", "member@gmail.com", null));

            assertThatThrownBy(() -> authService.googleLogin("idToken"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_GOOGLE_LINK_REJECTED));
            User after = userRepository.findByEmail("member@gmail.com").orElseThrow();
            assertThat(after.getUserId()).isEqualTo(existing.getUserId());
            assertThat(after.getGoogleSub()).isNull();
            assertThat(after.getPasswordHash()).isNotNull();
        }

        @Test
        @DisplayName("같은 이메일이라도 비밀번호가 없는 계정(Google 계정)이면 Google 계정을 연결한다")
        void existingPasswordlessAccount_linksGoogleAccount() {
            stubTokens();
            User existing = userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("member@gmail.com").role(UserRole.USER).build());
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-3", "member@gmail.com", null));

            AuthResponse response = authService.googleLogin("idToken");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
            assertThat(userRepository.findByEmail("member@gmail.com").orElseThrow().getGoogleSub())
                    .isEqualTo("google-sub-3");
        }

        @Test
        @DisplayName("같은 이메일 계정에 다른 Google 계정이 연결되어 있으면 덮어쓰지 않고 AUTH_GOOGLE_ACCOUNT_CONFLICT로 거부한다")
        void emailLinkedToOtherGoogleAccount_rejects() {
            User existing = userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("work@company.com").googleSub("google-sub-old")
                    .role(UserRole.USER).build());
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-new", "work@company.com", null));

            assertThatThrownBy(() -> authService.googleLogin("idToken"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_GOOGLE_ACCOUNT_CONFLICT));
            assertThat(userRepository.findById(existing.getUserId()).orElseThrow().getGoogleSub())
                    .isEqualTo("google-sub-old");
        }

        @Test
        @DisplayName("검증 실패한 토큰이면 AUTH_INVALID_GOOGLE_TOKEN 예외가 전파되고 사용자는 생성되지 않는다")
        void invalidToken_throwsException() {
            given(googleIdTokenVerifier.verify("badToken"))
                    .willThrow(new BusinessException(ErrorCode.AUTH_INVALID_GOOGLE_TOKEN));

            assertThatThrownBy(() -> authService.googleLogin("badToken"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_GOOGLE_TOKEN));
            assertThat(userRepository.findByEmail("x@gmail.com")).isEmpty();
        }

        @Test
        @DisplayName("소셜 전용 계정은 비밀번호 로그인이 거부된다")
        void socialOnlyAccount_cannotLoginWithPassword() {
            userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("social@gmail.com").googleSub("google-sub-4")
                    .role(UserRole.USER).build());
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            assertThatThrownBy(() -> authService.login(new LoginRequest("social@gmail.com", "password123")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
        }

        @Test
        @DisplayName("탈퇴한 Google 계정은 로그인되지 않고 같은 계정으로 새로 가입할 수 있다")
        void withdrawnGoogleAccount_canSignUpAgain() {
            stubTokens();
            User withdrawn = userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("back@gmail.com").googleSub("google-sub-5")
                    .role(UserRole.USER).build()).requestWithdrawal(false);
            userRepository.save(withdrawn);
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-5", "back@gmail.com", "새회원"));

            AuthResponse response = authService.googleLogin("idToken");

            assertThat(response.userId()).isNotEqualTo(withdrawn.getUserId());
            assertThat(userRepository.findByGoogleSub("google-sub-5").orElseThrow().getUserId())
                    .isEqualTo(response.userId());
        }
    }

    @Nested
    @DisplayName("비밀번호 확인 후 Google 계정 연결")
    class GoogleLink {

        private void stubTokens() {
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
        }

        @Test
        @DisplayName("비밀번호가 맞으면 Google 계정을 연결하고 비밀번호는 그대로 둔다")
        void correctPassword_linksAndKeepsPassword() {
            stubTokens();
            User existing = savedUser("member@gmail.com", "password123");
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            AuthResponse response = authService.linkGoogleWithPassword("idToken", "password123");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
            User after = userRepository.findById(existing.getUserId()).orElseThrow();
            assertThat(after.getGoogleSub()).isEqualTo("google-sub-7");
            assertThat(after.getPasswordHash()).isEqualTo(existing.getPasswordHash());
            verify(redisTemplate).delete(RedisKeyConstants.LOGIN_FAIL_PREFIX + "member@gmail.com");
        }

        @Test
        @DisplayName("비밀번호가 틀리면 연결하지 않고 로그인 실패 횟수를 센다")
        void wrongPassword_rejectsAndCountsFailure() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            User existing = savedUser("member@gmail.com", "password123");
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            assertThatThrownBy(() -> authService.linkGoogleWithPassword("idToken", "wrongPassword"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_INVALID_CREDENTIALS));
            assertThat(userRepository.findById(existing.getUserId()).orElseThrow().getGoogleSub()).isNull();
            verify(valueOperations).increment(RedisKeyConstants.LOGIN_FAIL_PREFIX + "member@gmail.com");
        }

        @Test
        @DisplayName("비밀번호 로그인과 같은 잠금에 걸려 있으면 TOO_MANY_REQUESTS로 거부한다")
        void lockedOut_rejects() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            given(valueOperations.get(RedisKeyConstants.LOGIN_FAIL_PREFIX + "member@gmail.com")).willReturn("5");
            User existing = savedUser("member@gmail.com", "password123");
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            assertThatThrownBy(() -> authService.linkGoogleWithPassword("idToken", "password123"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.TOO_MANY_REQUESTS));
            assertThat(userRepository.findById(existing.getUserId()).orElseThrow().getGoogleSub()).isNull();
        }

        @Test
        @DisplayName("다른 Google 계정이 이미 연결된 계정이면 비밀번호가 맞아도 AUTH_GOOGLE_ACCOUNT_CONFLICT로 거부한다")
        void otherGoogleLinked_rejects() {
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
            User existing = userRepository.save(savedUser("member@gmail.com", "password123").withGoogleSub("google-sub-old"));
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-new", "member@gmail.com", null));

            assertThatThrownBy(() -> authService.linkGoogleWithPassword("idToken", "password123"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_GOOGLE_ACCOUNT_CONFLICT));
            assertThat(userRepository.findById(existing.getUserId()).orElseThrow().getGoogleSub())
                    .isEqualTo("google-sub-old");
        }

        @Test
        @DisplayName("이미 연결된 Google 계정이면 비밀번호를 보지 않고 그대로 로그인한다")
        void alreadyLinked_logsIn() {
            stubTokens();
            User existing = userRepository.save(savedUser("member@gmail.com", "password123").withGoogleSub("google-sub-7"));
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            AuthResponse response = authService.linkGoogleWithPassword("idToken", "anything");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
        }

        @Test
        @DisplayName("같은 이메일의 계정이 없으면 USER_NOT_FOUND로 거부한다")
        void noAccount_rejects() {
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "nobody@gmail.com", null));

            assertThatThrownBy(() -> authService.linkGoogleWithPassword("idToken", "password123"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_NOT_FOUND));
        }

        @Test
        @DisplayName("잠금 전 조회 뒤 동시 요청이 같은 Google 계정을 먼저 연결했으면 비밀번호를 보지 않고 그대로 로그인한다")
        void sameSubLinkedConcurrently_logsIn() {
            useRepositoryMissingGoogleSub();
            stubTokens();
            User existing = userRepository.save(savedUser("member@gmail.com", "password123").withGoogleSub("google-sub-7"));
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            AuthResponse response = authService.linkGoogleWithPassword("idToken", "anything");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
        }

        @Test
        @DisplayName("Google 로그인도 잠금 전 조회 뒤 같은 Google 계정이 먼저 연결됐으면 그대로 로그인한다")
        void googleLogin_sameSubLinkedConcurrently_logsIn() {
            useRepositoryMissingGoogleSub();
            stubTokens();
            User existing = userRepository.save(savedUser("member@gmail.com", "password123").withGoogleSub("google-sub-7"));
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-7", "member@gmail.com", null));

            AuthResponse response = authService.googleLogin("idToken");

            assertThat(response.userId()).isEqualTo(existing.getUserId());
        }

        /** 잠금 없는 Google 계정 ID 조회가 동시 요청의 연결을 아직 보지 못한 상황을 흉내 낸다. */
        private void useRepositoryMissingGoogleSub() {
            userRepository = new FakeUserRepository() {
                @Override
                public Optional<User> findByGoogleSub(String googleSub) {
                    return Optional.empty();
                }
            };
            authService = new AuthService(userRepository, passwordEncoder, jwtProvider, redisTemplate, emailPort,
                    googleIdTokenVerifier, consentUseCase, notificationSettingsRepository);
        }
    }

    @Nested
    @DisplayName("가입 시 동의 기록")
    class SignupConsents {

        private final List<ConsentAgreement> consents = List.of(
                new ConsentAgreement(ConsentType.SERVICE, true),
                new ConsentAgreement(ConsentType.PRIVACY, true),
                new ConsentAgreement(ConsentType.SENSITIVE, false));

        private void stubTokens() {
            given(jwtProvider.generateAccessToken(any(), anyString())).willReturn("accessToken");
            given(jwtProvider.generateRefreshToken(any())).willReturn("refreshToken");
            given(jwtProvider.getRefreshTokenExpiration()).willReturn(604800000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);
        }

        @Test
        @DisplayName("이메일 가입에 동의 항목이 있으면 가입한 사용자의 ID로 기록한다")
        void passwordSignup_recordsConsentsForSavedUser() {
            stubTokens();

            authService.signUp(new SignUpRequest("consent@example.com", "password123", LocalDate.of(2000, 1, 1), null, consents));

            UUID savedId = userRepository.findByEmail("consent@example.com").orElseThrow().getUserId();
            verify(consentUseCase).recordSignupConsents(savedId, consents);
        }

        @Test
        @DisplayName("동의 항목을 생략한 이메일 가입은 동의를 기록하지 않는다")
        void passwordSignup_withoutConsents_recordsNothing() {
            stubTokens();

            authService.signUp(new SignUpRequest("plain@example.com", "password123", LocalDate.of(2000, 1, 1)));

            verify(consentUseCase, never()).recordSignupConsents(any(), any());
        }

        @Test
        @DisplayName("동의 기록이 거부되면 예외가 전파되고 토큰을 발급하지 않는다")
        void passwordSignup_consentRejected_issuesNoTokens() {
            doThrow(new BusinessException(ErrorCode.CONSENT_REQUIRED))
                    .when(consentUseCase).recordSignupConsents(any(), any());

            assertThatThrownBy(() -> authService.signUp(
                    new SignUpRequest("reject@example.com", "password123", LocalDate.of(2000, 1, 1), null, consents)))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CONSENT_REQUIRED));
            verify(jwtProvider, never()).generateAccessToken(any(), anyString());
        }

        @Test
        @DisplayName("신규 Google 가입에 동의 항목이 있으면 가입한 사용자의 ID로 기록한다")
        void newGoogleUser_recordsConsents() {
            stubTokens();
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-c1", "gconsent@gmail.com", "동의자"));

            authService.googleLogin("idToken", consents);

            UUID savedId = userRepository.findByEmail("gconsent@gmail.com").orElseThrow().getUserId();
            verify(consentUseCase).recordSignupConsents(savedId, consents);
        }

        @Test
        @DisplayName("기존 계정 Google 로그인에서는 보낸 동의 항목을 기록하지 않는다")
        void existingGoogleUser_ignoresConsents() {
            stubTokens();
            userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("old@gmail.com").googleSub("google-sub-c2")
                    .role(UserRole.USER).build());
            given(googleIdTokenVerifier.verify("idToken"))
                    .willReturn(new GoogleIdentity("google-sub-c2", "old@gmail.com", null));

            authService.googleLogin("idToken", consents);

            verify(consentUseCase, never()).recordSignupConsents(any(), any());
        }
    }

    @Nested
    @DisplayName("로그아웃")
    class Logout {

        @Test
        @DisplayName("RT를 삭제하고 AT를 블랙리스트에 등록한다")
        void success() {
            UUID userId = UUID.randomUUID();
            String accessToken = "accessToken";
            given(jwtProvider.getRemainingExpiration(accessToken)).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            authService.logout(accessToken, userId);

            verify(redisTemplate).delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);
            verify(valueOperations).set(eq(RedisKeyConstants.BLACKLIST_PREFIX + accessToken), eq("logout"), anyLong(), any());
        }
    }
}
