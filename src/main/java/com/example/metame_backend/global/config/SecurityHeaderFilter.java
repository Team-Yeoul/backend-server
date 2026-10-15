package com.example.metame_backend.global.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class SecurityHeaderFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // Referrer-Policy: 레퍼러 정보 최소 공개
        httpResponse.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

        // X-Permitted-Cross-Domain-Policies: PDF 플러그인에서 교차 도메인 정책 로드 금지
        httpResponse.setHeader("X-Permitted-Cross-Domain-Policies", "none");

        // X-Content-Type-Options: MIME type 스니핑 방지 (Spring Security에서도 설정하지만 명시)
        httpResponse.setHeader("X-Content-Type-Options", "nosniff");

        // Permissions-Policy: 브라우저 기능 제한 (이전 Feature-Policy)
        httpResponse.setHeader("Permissions-Policy", "geolocation=(), microphone=(), camera=()");

        chain.doFilter(request, response);
    }
}
