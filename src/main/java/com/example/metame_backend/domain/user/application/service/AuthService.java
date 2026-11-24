package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort.GoogleIdentity;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetConfirmRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetVerifyRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import com.example.metame_backend.global.security.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService implements AuthUseCase {

    private static final int LOGIN_MAX_ATTEMPTS = 5;
    private static final long LOGIN_LOCKOUT_MINUTES = 15;
    private static final int PASSWORD_RESET_MAX_ATTEMPTS = 5;
    private static final long PASSWORD_RESET_ATTEMPT_WINDOW_MINUTES = 10;
    private static final long PASSWORD_RESET_REQUEST_COOLDOWN_SECONDS = 60;

    /**
     * 리프레시 토큰 회전을 원자적으로 수행한다. 저장된 값이 제출한 토큰과 같을 때만 새 토큰으로 바꾼다.
     * 비밀번호 재설정이 먼저 키를 지웠거나 다른 요청이 먼저 회전했다면 1을 반환하지 않고 아무것도 쓰지 않는다.
     */
    private static final RedisScript<Long> ROTATE_REFRESH_TOKEN = RedisScript.of(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then "
                    + "redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3]) return 1 "
                    + "else return 0 end",
            Long.class);

    /** 맞은 확인의 횟수 차감과, 0 이하가 되면 카운터 삭제를 한 번에 수행한다(동시 실패 증가와 경쟁하지 않도록). */
    private static final RedisScript<Long> REFUND_RESET_ATTEMPT = RedisScript.of(
            "local n = redis.call('DECR', KEYS[1]) if n <= 0 then redis.call('DEL', KEYS[1]) end return n",
            Long.class);

    private final UserRepositoryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final StringRedisTemplate redisTemplate;
    private final EmailPort emailPort;
    private final GoogleIdTokenVerifierPort googleIdTokenVerifier;
    private final ConsentUseCase consentUseCase;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;

    @Override
    @Transactional
    public AuthResponse signUp(SignUpRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        LocalDate birthDate = request.birthDate();
        if (birthDate.plusYears(14).isAfter(LocalDate.now())) {
            throw new BusinessException(ErrorCode.USER_UNDERAGE);
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = request.toDomain(passwordHash);
        User savedUser = userRepository.save(user);
        // 알림 설정 행을 가입 때 만들어 두면 이후 변경이 같은 행을 잠그고 직렬화된다.
        notificationSettingsRepository.save(NotificationSettings.defaultFor(savedUser.getUserId()));
        if (request.consents() != null) {
            consentUseCase.recordSignupConsents(savedUser.getUserId(), request.consents());
        }

        String accessToken = jwtProvider.generateAccessToken(savedUser.getUserId(), savedUser.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(savedUser.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + savedUser.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User signed up: userId={}, email={}", savedUser.getUserId(), savedUser.getEmail());
        return AuthResponse.of(accessToken, refreshToken, savedUser.getUserId(), savedUser.getRole().name());
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String loginFailKey = RedisKeyConstants.LOGIN_FAIL_PREFIX + request.email();
        checkLoginLockout(loginFailKey);

        // 행을 잠근 뒤 비밀번호를 확인하고 세션을 쓴다. 재설정이 같은 행을 잠그므로 두 흐름이 겹치지 않는다.
        Optional<User> userOpt = userRepository.findByEmailForUpdate(request.email());
        if (userOpt.isEmpty() || !passwordEncoder.matches(request.password(), userOpt.get().getPasswordHash())) {
            recordLoginFailure(loginFailKey);
            throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        User user = userOpt.get();
        if (user.getPasswordHash() == null) {
            // 소셜 전용 계정은 비밀번호 로그인 불가
            recordLoginFailure(loginFailKey);
            throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        redisTemplate.delete(loginFailKey);

        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User logged in: userId={}", user.getUserId());
        return AuthResponse.of(accessToken, refreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    @Transactional
    public AuthResponse googleLogin(String idToken, List<ConsentAgreement> consents) {
        GoogleIdentity identity = googleIdTokenVerifier.verify(idToken);

        Optional<User> linked = userRepository.findByGoogleSub(identity.sub());
        if (linked.isPresent()) {
            return issueTokens(linked.get());
        }

        // 비밀번호 로그인·연결과 같은 행 잠금을 잡아, 같은 계정에 대한 동시 연결이 서로 끼어들지 않게 한다
        Optional<User> sameEmail = userRepository.findByEmailForUpdate(identity.email());
        if (sameEmail.isEmpty()) {
            return issueTokens(createGoogleUser(identity, consents));
        }
        User existing = sameEmail.get();
        // 잠금 전 조회 이후 동시 요청이 같은 Google 계정을 먼저 연결했으면 그대로 로그인한다
        if (identity.sub().equals(existing.getGoogleSub())) {
            return issueTokens(existing);
        }
        rejectIfOtherGoogleLinked(existing);
        if (existing.getPasswordHash() != null) {
            // 이메일 가입은 이메일 인증을 하지 않으므로, 비밀번호 계정은 누군가 피해자 이메일로 미리 만들어 둔 계정일 수 있다.
            // 자동으로 연결하지 않고, 그 계정의 비밀번호를 확인하는 연결(POST /v1/auth/google/link)로 보낸다.
            log.info("Google login needs password confirmation to link userId={}", existing.getUserId());
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_LINK_REJECTED);
        }
        // 비밀번호가 없는 계정은 Google로 만든 계정뿐이라, 같은 이메일이면 연결한다
        return issueTokens(linkGoogleAccount(existing, identity.sub()));
    }

    @Override
    @Transactional
    public AuthResponse linkGoogleWithPassword(String idToken, String password) {
        GoogleIdentity identity = googleIdTokenVerifier.verify(idToken);

        // 이미 연결된 Google 계정이면(연결 요청을 두 번 보낸 경우 등) 그대로 로그인한다
        Optional<User> linked = userRepository.findByGoogleSub(identity.sub());
        if (linked.isPresent()) {
            return issueTokens(linked.get());
        }

        User existing = userRepository.findByEmailForUpdate(identity.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        // 잠금 전 조회 이후 동시 요청이 같은 Google 계정을 먼저 연결했으면 그대로 로그인한다
        if (identity.sub().equals(existing.getGoogleSub())) {
            return issueTokens(existing);
        }

        // 비밀번호 로그인과 같은 실패 카운터를 써서, 이 API로 비밀번호를 대입해 보는 것도 함께 막는다.
        // 행 잠금을 잡은 뒤에 확인해야, 동시에 몰린 요청도 앞선 요청이 기록한 실패 횟수를 보고 막힌다.
        String loginFailKey = RedisKeyConstants.LOGIN_FAIL_PREFIX + identity.email();
        checkLoginLockout(loginFailKey);
        rejectIfOtherGoogleLinked(existing);
        if (existing.getPasswordHash() != null) {
            if (!passwordEncoder.matches(password, existing.getPasswordHash())) {
                recordLoginFailure(loginFailKey);
                throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
            }
            redisTemplate.delete(loginFailKey);
        }
        return issueTokens(linkGoogleAccount(existing, identity.sub()));
    }

    /**
     * 같은 이메일 계정에 이미 다른 Google 계정이 연결되어 있으면 덮어쓰지 않는다.
     * (회사·학교 계정처럼 같은 이메일이 다른 사람의 Google 계정에 다시 배정될 수 있다)
     * 이 메서드는 연결된 ID가 요청한 Google 계정 ID와 같은 경우를 걸러 낸 뒤에만 부르므로, 연결된 ID가 있으면 곧 다른 Google 계정이다.
     */
    private void rejectIfOtherGoogleLinked(User existing) {
        if (existing.getGoogleSub() != null) {
            log.warn("Google login rejected: email is linked to another Google account userId={}", existing.getUserId());
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_ACCOUNT_CONFLICT);
        }
    }

    private User linkGoogleAccount(User existing, String googleSub) {
        log.info("Linking Google account to existing userId={}", existing.getUserId());
        return userRepository.save(existing.withGoogleSub(googleSub));
    }

    private User createGoogleUser(GoogleIdentity identity, List<ConsentAgreement> consents) {
        // 구글 로그인은 생년월일을 받지 않으므로 birthDate는 비워 둔다
        User user = User.builder()
                .username(identity.name() != null ? identity.name().strip() : generateDefaultUsername())
                .email(identity.email())
                .googleSub(identity.sub())
                .role(UserRole.USER)
                .build();
        User saved = userRepository.save(user);
        notificationSettingsRepository.save(NotificationSettings.defaultFor(saved.getUserId()));
        if (consents != null) {
            consentUseCase.recordSignupConsents(saved.getUserId(), consents);
        }
        log.info("User signed up with Google: userId={}", saved.getUserId());
        return saved;
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User logged in with Google: userId={}", user.getUserId());
        return AuthResponse.of(accessToken, refreshToken, user.getUserId(), user.getRole().name());
    }

    private String generateDefaultUsername() {
        return "메타미" + String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }

    @Override
    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        if (!jwtProvider.validateToken(refreshToken) || !jwtProvider.isRefreshToken(refreshToken)) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        UUID userId = jwtProvider.getUserIdFromToken(refreshToken);
        String key = RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId;

        // 1) 비변경 확인: 저장된 토큰이 아니면 사용자 조회 전에 거절한다
        if (!refreshToken.equals(redisTemplate.opsForValue().get(key))) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }
        // 2) 응답에 필요한 값을 모두 먼저 준비한다. 이 단계에서 실패해도 저장된 토큰은 그대로 남는다
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String newRefreshToken = jwtProvider.generateRefreshToken(userId);

        // 3) 마지막에 원자적으로 교체한다. 그 사이에 재설정이나 다른 회전이 끼었다면 실패하고 아무것도 쓰지 않는다
        Long rotated = redisTemplate.execute(
                ROTATE_REFRESH_TOKEN,
                List.of(key),
                refreshToken,
                newRefreshToken,
                String.valueOf(jwtProvider.getRefreshTokenExpiration())
        );
        if (rotated == null || rotated != 1L) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        return AuthResponse.of(accessToken, newRefreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    public void requestPasswordReset(PasswordResetRequest request) {
        String cooldownKey = RedisKeyConstants.PASSWORD_RESET_REQUEST_PREFIX + request.email();
        Boolean firstRequest = redisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", PASSWORD_RESET_REQUEST_COOLDOWN_SECONDS, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(firstRequest)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }

        Optional<User> userOpt = userRepository.findByEmail(request.email());
        if (userOpt.isEmpty()) {
            log.info("Password reset requested for non-existent email (suppressed)");
            return;
        }

        String otp = generateOtp();
        redisTemplate.opsForValue().set(
                RedisKeyConstants.PASSWORD_RESET_PREFIX + request.email(),
                otp,
                10,
                TimeUnit.MINUTES
        );

        emailPort.sendPasswordResetEmail(request.email(), otp);
        log.info("Password reset OTP issued for userId={}", userOpt.get().getUserId());
    }

    @Override
    @Transactional
    public void confirmPasswordReset(PasswordResetConfirmRequest request) {
        String otpKey = RedisKeyConstants.PASSWORD_RESET_PREFIX + request.email();
        String attemptKey = RedisKeyConstants.PASSWORD_RESET_ATTEMPT_PREFIX + request.email();
        checkResetCode(request.email(), request.code());

        // 로그인과 같은 행 잠금을 먼저 잡는다. 진행 중인 로그인은 끝날 때까지 기다리고, 끝난 뒤에는 세션을 지운다.
        User user = userRepository.findByEmailForUpdate(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        userRepository.save(user.withPasswordHash(passwordEncoder.encode(request.newPassword())));
        redisTemplate.delete(otpKey);
        redisTemplate.delete(attemptKey);
        // 비밀번호가 바뀌었으므로 기존 세션(Refresh Token)을 모두 무효화한다
        redisTemplate.delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId());

        log.info("Password reset confirmed for userId={}", user.getUserId());
    }

    @Override
    public void verifyPasswordResetCode(PasswordResetVerifyRequest request) {
        checkResetCode(request.email(), request.code());
    }

    /**
     * 재설정 인증번호를 확인한다. 확인과 재설정이 같은 시도 횟수(PRA)를 함께 쓰므로 합쳐서 제한된다.
     * 맞아도 OTP를 지우지 않는다. 지우는 일은 비밀번호를 바꿀 때(confirm) 한다.
     */
    private void checkResetCode(String email, String code) {
        String otpKey = RedisKeyConstants.PASSWORD_RESET_PREFIX + email;
        String attemptKey = RedisKeyConstants.PASSWORD_RESET_ATTEMPT_PREFIX + email;

        Long attempts = redisTemplate.opsForValue().increment(attemptKey);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(attemptKey, PASSWORD_RESET_ATTEMPT_WINDOW_MINUTES, TimeUnit.MINUTES);
        }
        if (attempts != null && attempts > PASSWORD_RESET_MAX_ATTEMPTS) {
            redisTemplate.delete(otpKey);
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }

        String storedOtp = redisTemplate.opsForValue().get(otpKey);
        if (storedOtp == null || !storedOtp.equals(code)) {
            throw new BusinessException(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID);
        }
        // 맞은 확인은 횟수에서 뺀다. 틀린 시도만 세고, confirm이 같은 코드로 한 번 더 확인해도 잠기지 않게 한다.
        redisTemplate.execute(REFUND_RESET_ATTEMPT, List.of(attemptKey));
    }

    private void checkLoginLockout(String loginFailKey) {
        String failCount = redisTemplate.opsForValue().get(loginFailKey);
        if (failCount != null && Integer.parseInt(failCount) >= LOGIN_MAX_ATTEMPTS) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
        }
    }

    private void recordLoginFailure(String loginFailKey) {
        Long count = redisTemplate.opsForValue().increment(loginFailKey);
        if (count != null && count == 1L) {
            redisTemplate.expire(loginFailKey, LOGIN_LOCKOUT_MINUTES, TimeUnit.MINUTES);
        }
    }

    private String generateOtp() {
        return String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }

    @Override
    public void logout(String accessToken, UUID userId) {
        redisTemplate.delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);

        long remainingExpiration = jwtProvider.getRemainingExpiration(accessToken);
        if (remainingExpiration > 0) {
            redisTemplate.opsForValue().set(
                    RedisKeyConstants.BLACKLIST_PREFIX + accessToken,
                    "logout",
                    remainingExpiration,
                    TimeUnit.MILLISECONDS
            );
        }

        log.info("User logged out: userId={}", userId);
    }
}
