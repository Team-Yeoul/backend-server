package com.example.metame_backend.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RequestBodySizeLimitFilter 단위 테스트")
class RequestBodySizeLimitFilterTest {

    private final RequestBodySizeLimitFilter filter = new RequestBodySizeLimitFilter();

    /** 길이를 모르는 요청(chunked)을 흉내 낸다. */
    private static final class UnknownLengthRequest extends MockHttpServletRequest {
        UnknownLengthRequest() {
            super("POST", "/v1/daily-records");
        }

        @Override
        public long getContentLengthLong() {
            return -1;
        }
    }

    @Test
    @DisplayName("본문 길이가 한도를 넘으면 413으로 거절하고 컨트롤러로 넘기지 않는다")
    void rejectsDeclaredOversizeBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/daily-records");
        request.setContent(new byte[(int) RequestBodySizeLimitFilter.MAX_BODY_BYTES + 1]);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> reached.set(true));

        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(response.getContentAsString()).contains("PAYLOAD_TOO_LARGE");
        assertThat(reached).isFalse();
    }

    @Test
    @DisplayName("길이를 모르는 요청도 읽는 중에 한도를 넘으면 읽기를 끊는다")
    void stopsReadingUndeclaredOversizeBody() throws Exception {
        UnknownLengthRequest request = new UnknownLengthRequest();
        request.setContent(new byte[(int) RequestBodySizeLimitFilter.MAX_BODY_BYTES + 10]);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean failed = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> {
            try {
                req.getInputStream().readAllBytes();
            } catch (IOException e) {
                failed.set(true);
            }
        });

        assertThat(failed).isTrue();
    }

    @Test
    @DisplayName("한도 안의 요청은 그대로 통과한다")
    void passesNormalRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/daily-records");
        request.setContent("{\"user_answer\":\"짧은 답변\"}".getBytes());
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> {
            reached.set(true);
            assertThat(req.getInputStream().readAllBytes()).isNotEmpty();
        });

        assertThat(reached).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
