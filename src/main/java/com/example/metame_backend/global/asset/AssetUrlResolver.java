package com.example.metame_backend.global.asset;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * DB에는 S3 객체 키(예: {@code monsters/png/SEESAW/1.png})만 저장하고,
 * 응답으로 내보낼 때 CDN 기본 주소를 붙여 공개 URL로 바꾼다.
 */
@Component
public class AssetUrlResolver {

    private final String baseUrl;

    public AssetUrlResolver(@Value("${metame.assets.base-url:}") String baseUrl) {
        this.baseUrl = stripTrailingSlash(baseUrl);
    }

    public String resolve(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) {
            return null;
        }
        if (keyOrUrl.startsWith("http://") || keyOrUrl.startsWith("https://")) {
            return keyOrUrl;
        }
        if (baseUrl.isEmpty()) {
            return keyOrUrl;
        }
        return baseUrl + "/" + stripLeadingSlash(keyOrUrl);
    }

    private static String stripTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static String stripLeadingSlash(String value) {
        return value.startsWith("/") ? value.substring(1) : value;
    }
}
