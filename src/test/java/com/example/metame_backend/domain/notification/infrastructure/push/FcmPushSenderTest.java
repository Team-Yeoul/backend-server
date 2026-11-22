package com.example.metame_backend.domain.notification.infrastructure.push;

import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort.PushMessage;
import com.example.metame_backend.domain.notification.application.port.out.PushSenderPort.PushResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FcmPushSender (로컬 FCM 대역 서버 사용)")
class FcmPushSenderTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    private String baseUrl;
    private final List<String> sendAuthHeaders = new CopyOnWriteArrayList<>();
    private final List<String> sendBodies = new CopyOnWriteArrayList<>();
    private final List<String> tokenForms = new CopyOnWriteArrayList<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            tokenForms.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "{\"access_token\":\"TEST_TOKEN\",\"expires_in\":3600}");
        });
        server.createContext("/v1/projects/demo-project/messages:send", exchange -> {
            sendAuthHeaders.add(exchange.getRequestHeaders().getFirst("Authorization"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            sendBodies.add(body);
            if (body.contains("dead-token")) {
                respond(exchange, 404, "{\"error\":{\"status\":\"NOT_FOUND\",\"details\":[{\"errorCode\":\"UNREGISTERED\"}]}}");
            } else if (body.contains("bad-format")) {
                respond(exchange, 400, "{\"error\":{\"message\":\"The registration token is not a valid FCM registration token\"}}");
            } else {
                respond(exchange, 200, "{\"name\":\"projects/demo-project/messages/1\"}");
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private Path writeServiceAccount() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        Map<String, Object> json = Map.of(
                "client_email", "push@demo-project.iam.gserviceaccount.com",
                "private_key", pem,
                "token_uri", baseUrl + "/token");
        Path file = tempDir.resolve("service-account.json");
        Files.writeString(file, new ObjectMapper().writeValueAsString(json));
        return file;
    }

    private FcmPushSender sender() throws Exception {
        return new FcmPushSender("demo-project", writeServiceAccount().toString(), baseUrl, new ObjectMapper());
    }

    @Test
    @DisplayName("JWT로 액세스 토큰을 받아 FCM v1 API에 Bearer로 보낸다")
    void sendsWithOAuthBearerToken() throws Exception {
        PushResult result = sender().send(new PushMessage("good-token", "제목", "본문", Map.of("type", "COGNI_FOUND")));

        assertThat(result).isEqualTo(PushResult.DELIVERED);
        assertThat(sendAuthHeaders).containsExactly("Bearer TEST_TOKEN");
        assertThat(sendBodies.get(0)).contains("\"token\":\"good-token\"", "\"title\":\"제목\"", "\"type\":\"COGNI_FOUND\"");
        assertThat(tokenForms.get(0)).contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer");
    }

    @Test
    @DisplayName("액세스 토큰은 만료 전까지 다시 받지 않는다")
    void cachesAccessToken() throws Exception {
        FcmPushSender sender = sender();
        sender.send(new PushMessage("good-token", "a", "b", Map.of()));
        sender.send(new PushMessage("good-token", "a", "b", Map.of()));

        assertThat(tokenForms).hasSize(1);
    }

    @Test
    @DisplayName("UNREGISTERED와 잘못된 등록 토큰은 INVALID_TOKEN, 그 밖의 실패는 FAILED")
    void classifiesFailures() throws Exception {
        FcmPushSender sender = sender();

        assertThat(sender.send(new PushMessage("dead-token", "a", "b", Map.of()))).isEqualTo(PushResult.INVALID_TOKEN);
        assertThat(sender.send(new PushMessage("bad-format", "a", "b", Map.of()))).isEqualTo(PushResult.INVALID_TOKEN);
        assertThat(FcmPushSender.isInvalidToken(500, "UNREGISTERED")).isFalse();
    }

    @Test
    @DisplayName("프로젝트 ID나 서비스 계정 설정이 없으면 기동 시 실패한다")
    void failsFastWithoutConfiguration() throws Exception {
        assertThatThrownBy(() -> new FcmPushSender("", writeServiceAccount().toString(), baseUrl, new ObjectMapper()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new FcmPushSender("demo-project", "", baseUrl, new ObjectMapper()))
                .isInstanceOf(IllegalStateException.class);
    }
}
