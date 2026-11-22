package com.example.metame_backend.domain.notification.infrastructure.push;

import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

/**
 * FCM HTTP v1 API로 푸시를 보낸다.
 * 서비스 계정 키(JSON)로 JWT를 만들어 OAuth 액세스 토큰을 받고, 만료 전까지 재사용한다.
 * 설정: metame.push.provider=fcm, metame.push.fcm.project-id, metame.push.fcm.credentials-file.
 * 설정이 없으면 기동할 때 실패한다(조용히 푸시가 빠지는 일을 막는다).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "metame.push.provider", havingValue = "fcm")
public class FcmPushSender implements PushSenderPort {

    static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final Duration ASSERTION_LIFETIME = Duration.ofHours(1);
    private static final Duration TOKEN_REFRESH_MARGIN = Duration.ofMinutes(5);
    private static final String DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token";

    private final String projectId;
    private final String fcmBaseUrl;
    private final ServiceAccount account;
    private final RestClient restClient;
    private volatile CachedToken cachedToken;

    public FcmPushSender(@Value("${metame.push.fcm.project-id:}") String projectId,
                         @Value("${metame.push.fcm.credentials-file:}") String credentialsFile,
                         @Value("${metame.push.fcm.base-url:https://fcm.googleapis.com}") String fcmBaseUrl,
                         ObjectMapper objectMapper) {
        if (projectId == null || projectId.isBlank()) {
            throw new IllegalStateException("metame.push.fcm.project-id가 비어 있습니다. FCM 프로젝트 ID를 설정하세요.");
        }
        if (credentialsFile == null || credentialsFile.isBlank()) {
            throw new IllegalStateException("metame.push.fcm.credentials-file이 비어 있습니다. 서비스 계정 JSON 경로를 설정하세요.");
        }
        this.projectId = projectId;
        this.fcmBaseUrl = requireSecureUrl(fcmBaseUrl.replaceAll("/+$", ""), "metame.push.fcm.base-url");
        this.account = ServiceAccount.load(Path.of(credentialsFile), objectMapper);
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public PushResult send(PushMessage message) {
        Map<String, Object> body = Map.of("message", Map.of(
                "token", message.token(),
                "notification", Map.of("title", message.title(), "body", message.body()),
                "data", message.data()));
        try {
            restClient.post()
                    .uri(fcmBaseUrl + "/v1/projects/{project}/messages:send", projectId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            return PushResult.DELIVERED;
        } catch (RestClientResponseException e) {
            if (isInvalidToken(e.getStatusCode().value(), e.getResponseBodyAsString())) {
                return PushResult.INVALID_TOKEN;
            }
            log.warn("FCM send failed: status={}", e.getStatusCode().value());
            return PushResult.FAILED;
        }
    }

    /** 404 UNREGISTERED(앱 삭제·토큰 만료)과 잘못된 등록 토큰 형식(400)만 무효 토큰으로 본다. */
    static boolean isInvalidToken(int status, String responseBody) {
        if (responseBody == null) {
            return false;
        }
        return (status == 404 && responseBody.contains("UNREGISTERED"))
                || (status == 400 && responseBody.contains("registration token"));
    }

    /**
     * 액세스 토큰과 서명된 JWT가 평문 네트워크로 나가지 않도록 https만 허용한다.
     * 예외는 같은 머신의 루프백 주소(localhost, 127.0.0.1, [::1])뿐이다. 외부 주소의 http는 설정 오류로 본다.
     */
    static String requireSecureUrl(String url, String setting) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(setting + " 값이 올바른 URL이 아닙니다.", e);
        }
        String host = uri.getHost();
        boolean loopback = host != null && (host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]"));
        if ("https".equalsIgnoreCase(uri.getScheme()) || ("http".equalsIgnoreCase(uri.getScheme()) && loopback)) {
            return url;
        }
        throw new IllegalStateException(setting + "은 https 주소여야 합니다.");
    }

    synchronized String accessToken() {
        Instant now = Instant.now();
        if (cachedToken != null && now.isBefore(cachedToken.expiresAt().minus(TOKEN_REFRESH_MARGIN))) {
            return cachedToken.value();
        }
        String assertion = Jwts.builder()
                .issuer(account.clientEmail())
                .subject(account.clientEmail())
                .audience().add(account.tokenUri()).and()
                .claim("scope", SCOPE)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ASSERTION_LIFETIME)))
                .signWith(account.privateKey(), Jwts.SIG.RS256)
                .compact();
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
        form.add("assertion", assertion);
        TokenResponse response = restClient.post()
                .uri(account.tokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
        if (response == null || response.accessToken() == null) {
            throw new IllegalStateException("FCM 액세스 토큰 응답이 비어 있습니다.");
        }
        cachedToken = new CachedToken(response.accessToken(), now.plusSeconds(response.expiresIn()));
        return cachedToken.value();
    }

    private record CachedToken(String value, Instant expiresAt) {
    }

    private record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn) {
    }

    /** 서비스 계정 JSON에서 필요한 값만 읽는다. */
    record ServiceAccount(String clientEmail, PrivateKey privateKey, String tokenUri) {

        static ServiceAccount load(Path file, ObjectMapper objectMapper) {
            try {
                JsonNode json = objectMapper.readTree(Files.readString(file));
                String email = requiredText(json, "client_email");
                String pem = requiredText(json, "private_key");
                String tokenUri = json.hasNonNull("token_uri") ? json.get("token_uri").asText() : DEFAULT_TOKEN_URI;
                requireSecureUrl(tokenUri, "token_uri");
                return new ServiceAccount(email, parsePrivateKey(pem), tokenUri);
            } catch (IOException | GeneralSecurityException e) {
                throw new IllegalStateException("FCM 서비스 계정 파일을 읽을 수 없습니다.", e);
            }
        }

        private static String requiredText(JsonNode json, String field) {
            if (!json.hasNonNull(field)) {
                throw new IllegalStateException("FCM 서비스 계정 파일에 " + field + " 항목이 없습니다.");
            }
            return json.get(field).asText();
        }

        static PrivateKey parsePrivateKey(String pem) throws GeneralSecurityException {
            String base64 = pem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            return KeyFactory.getInstance("RSA").generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        }
    }
}
