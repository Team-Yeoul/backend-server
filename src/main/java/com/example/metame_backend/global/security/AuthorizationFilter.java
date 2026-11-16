package com.example.metame_backend.global.security;

import com.example.metame_backend.global.exception.ErrorCode;
import org.springframework.data.redis.core.StringRedisTemplate;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuthorizationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    /** 인증 실패 사유를 담는 요청 속성 이름. 진입점이 읽어서 사유별 에러를 응답한다. */
    public static final String AUTH_FAILURE_ATTRIBUTE = "metame.auth.failure";

    private final JwtProvider jwtProvider;
    private final StringRedisTemplate redisTemplate;

    /**
     * 토큰이 있으면 검증하고, 성공하면 인증 정보를 설정한다.
     * 실패해도 요청을 막지 않고 익명으로 통과시킨다(로그인·재발급 같은 공개 API 보호). 실패 사유는
     * AUTH_FAILURE_ATTRIBUTE에 기록해 두고, 보호된 API에서 인증이 필요할 때 진입점이 사유별 에러를 응답한다.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token != null) {
            ErrorCode failure = checkAccessToken(token);
            if (failure == null) {
                UUID userId = jwtProvider.getUserIdFromToken(token);
                String role = jwtProvider.getRoleFromToken(token);

                CustomUserDetails userDetails = new CustomUserDetails(userId, role);
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

                SecurityContextHolder.getContext().setAuthentication(authentication);
                log.debug("Authenticated user: userId={}, role={}", userId, role);
            } else {
                request.setAttribute(AUTH_FAILURE_ATTRIBUTE, failure);
            }
        }

        filterChain.doFilter(request, response);
    }

    /** 실패 사유를 돌려준다. 성공이면 null. */
    private ErrorCode checkAccessToken(String token) {
        if (!jwtProvider.validateToken(token)) {
            return jwtProvider.isExpiredToken(token) ? ErrorCode.AUTH_ACCESS_TOKEN_EXPIRED : ErrorCode.AUTH_ACCESS_TOKEN_INVALID;
        }
        if (!jwtProvider.isAccessToken(token)) {
            return ErrorCode.AUTH_TOKEN_TYPE_MISMATCH;
        }
        try {
            if (Boolean.TRUE.equals(redisTemplate.hasKey("BL:" + token))) {
                log.warn("Attempt to use blacklisted token.");
                return ErrorCode.AUTH_TOKEN_REVOKED;
            }
        } catch (RuntimeException e) {
            // fail-closed: 블랙리스트를 확인할 수 없으면 로그아웃된 토큰일 수 있으므로 인증하지 않는다.
            log.error("Redis unavailable during blacklist check, rejecting authentication", e);
            return ErrorCode.AUTH_STORE_UNAVAILABLE;
        }
        return null;
    }

    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }
}
