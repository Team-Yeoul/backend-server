package com.example.metame_backend.domain.user.infrastructure.google;

import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

/**
 * Google tokeninfo 엔드포인트로 ID Token의 서명·만료를 검증하고,
 * 이 서비스의 클라이언트 ID(aud), 발급자(iss), 이메일 인증 여부를 직접 확인한다.
 */
@Slf4j
@Component
public class GoogleIdTokenVerifierAdapter implements GoogleIdTokenVerifierPort {

    private static final String TOKENINFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token={idToken}";
    private static final List<String> ALLOWED_ISSUERS = List.of("accounts.google.com", "https://accounts.google.com");

    private final RestTemplate restTemplate;
    private final List<String> allowedClientIds;

    public GoogleIdTokenVerifierAdapter(RestTemplate restTemplate,
                                        @Value("${google.client-ids:}") String clientIds) {
        this.restTemplate = restTemplate;
        this.allowedClientIds = Arrays.stream(clientIds.split(","))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (allowedClientIds.isEmpty()) {
            // 클라이언트 ID가 없으면 aud 검사를 할 수 없으므로 모든 토큰을 거부한다 (fail-closed)
            log.error("Google login rejected: google.client-ids is not configured");
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR);
        }

        JsonNode claims;
        try {
            claims = restTemplate.getForObject(TOKENINFO_URL, JsonNode.class, idToken);
        } catch (HttpStatusCodeException e) {
            // Google은 만료·서명 불일치 토큰에 400을, 형식이 깨진 토큰에 500을 응답한다.
            // 토큰 문제로 보고 401로 돌려준다. 5xx는 Google 쪽 장애일 수도 있으니 로그를 남긴다.
            if (e.getStatusCode().is5xxServerError()) {
                log.error("Google tokeninfo returned {} for id_token verification", e.getStatusCode(), e);
            }
            throw new BusinessException(ErrorCode.AUTH_INVALID_GOOGLE_TOKEN);
        } catch (RestClientException e) {
            log.error("Google tokeninfo request failed: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR);
        }

        return toIdentity(claims);
    }

    GoogleIdentity toIdentity(JsonNode claims) {
        String aud = text(claims, "aud");
        String iss = text(claims, "iss");
        String sub = text(claims, "sub");
        String email = text(claims, "email");
        boolean emailVerified = "true".equals(text(claims, "email_verified"));

        if (!allowedClientIds.contains(aud)
                || !ALLOWED_ISSUERS.contains(iss)
                || sub == null
                || email == null
                || !emailVerified) {
            throw new BusinessException(ErrorCode.AUTH_INVALID_GOOGLE_TOKEN);
        }
        return new GoogleIdentity(sub, email, text(claims, "name"));
    }

    private static String text(JsonNode claims, String field) {
        JsonNode node = claims == null ? null : claims.get(field);
        return node == null || node.isNull() || node.asText().isBlank() ? null : node.asText();
    }
}
