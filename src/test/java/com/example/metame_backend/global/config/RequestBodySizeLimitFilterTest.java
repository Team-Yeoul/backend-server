package com.example.metame_backend.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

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
    @DisplayName("길이를 모르는 요청도 스트림으로 읽는 중 한도를 넘으면 RequestBodyTooLargeException을 던진다")
    void streamedOversizeBodyThrowsSizeException() throws Exception {
        UnknownLengthRequest request = new UnknownLengthRequest();
        request.setContent(new byte[(int) RequestBodySizeLimitFilter.MAX_BODY_BYTES + 10]);
        AtomicReference<IOException> thrown = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            try {
                req.getInputStream().readAllBytes();
            } catch (IOException e) {
                thrown.set(e);
            }
        });

        assertThat(thrown.get()).isInstanceOf(RequestBodySizeLimitFilter.RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("getReader로 읽어도 같은 한도가 적용된다")
    void readerPathIsLimitedToo() throws Exception {
        UnknownLengthRequest request = new UnknownLengthRequest();
        request.setContent(new byte[(int) RequestBodySizeLimitFilter.MAX_BODY_BYTES + 10]);
        AtomicReference<IOException> thrown = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            try {
                req.getReader().readLine();
                req.getReader().lines().count();
                int ignored = req.getReader().read(new char[1024 * 1024]);
            } catch (IOException e) {
                thrown.set(e);
            }
        });

        assertThat(thrown.get()).isInstanceOf(RequestBodySizeLimitFilter.RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("여러 번 getInputStream을 불러도 바이트 예산을 공유한다")
    void budgetIsSharedAcrossStreamCalls() throws Exception {
        UnknownLengthRequest request = new UnknownLengthRequest();
        request.setContent(new byte[(int) RequestBodySizeLimitFilter.MAX_BODY_BYTES + 100]);
        AtomicReference<IOException> thrown = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            try {
                req.getInputStream().read(new byte[60_000]);
                req.getInputStream().read(new byte[10_000]); // 합계가 한도를 넘어야 한다
            } catch (IOException e) {
                thrown.set(e);
            }
        });

        assertThat(thrown.get()).isInstanceOf(RequestBodySizeLimitFilter.RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("멀티파트 요청은 415로 거절한다")
    void rejectsMultipart() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/daily-records");
        request.setContentType("multipart/form-data; boundary=x");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> reached.set(true));

        assertThat(response.getStatus()).isEqualTo(415);
        assertThat(reached).isFalse();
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
