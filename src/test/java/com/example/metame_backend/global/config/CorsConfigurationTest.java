package com.example.metame_backend.global.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.filter.CorsFilter;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigurationTest {

    @ParameterizedTest
    @CsvSource({
            "false, https://metame.kro.kr, /v1/auth/signup, POST",
            "false, https://metame.kro.kr, /v1/auth/login, POST",
            "false, https://metame.kro.kr, /v1/users/me/profile, GET",
            "false, http://localhost:3000, /v1/auth/signup, POST",
            "false, http://localhost:5173, /v1/auth/signup, POST",
            "true, https://metame.kro.kr, /v1/auth/signup, POST",
            "true, https://metame.kro.kr, /v1/auth/login, POST",
            "true, https://metame.kro.kr, /v1/users/me/profile, GET",
            "true, http://localhost:3000, /v1/auth/signup, POST",
            "true, https://main.d1k479vexv50mq.amplifyapp.com, /v1/auth/signup, POST"
    })
    void allowsPreflightForServiceAndConfiguredOrigins(
            boolean configuredOrigins, String origin, String path, String method) throws Exception {
        MockHttpServletRequest request = preflight(origin, path, method);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainInvoked = new AtomicBoolean();

        corsFilter(configuredOrigins).doFilter(request, response,
                (req, res) -> chainInvoked.set(true));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(origin);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)).isEqualTo("true");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS)).contains(method);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
                .contains("content-type", "authorization");
        assertThat(chainInvoked).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "false, https://untrusted.example",
            "true, https://untrusted.example",
            "true, https://metame.kro.kr.untrusted.example",
            "true, http://metame.kro.kr"
    })
    void rejectsUnlistedOrigins(boolean configuredOrigins, String origin) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        corsFilter(configuredOrigins).doFilter(preflight(origin, "/v1/auth/signup", "POST"), response,
                (req, res) -> { throw new AssertionError("Rejected preflight reached the application"); });

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    private CorsFilter corsFilter(boolean configuredOrigins) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        // Read production configuration, not the test classpath override.
        yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));
        String origins = yaml.getObject().getProperty("metame.cors.allowed-origin-patterns");
        MockEnvironment environment = new MockEnvironment();
        if (configuredOrigins) {
            environment.setProperty("METAME_ALLOWED_ORIGIN_PATTERNS",
                    "http://localhost:3000, https://main.d1k479vexv50mq.amplifyapp.com");
        }
        SecurityConfig securityConfig = new SecurityConfig(null);
        ReflectionTestUtils.setField(securityConfig, "allowedOriginPatterns",
                environment.resolveRequiredPlaceholders(origins));
        return new CorsFilter(securityConfig.corsConfigurationSource());
    }

    private MockHttpServletRequest preflight(String origin, String path, String method) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", path);
        request.addHeader(HttpHeaders.ORIGIN, origin);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type,authorization");
        return request;
    }
}
