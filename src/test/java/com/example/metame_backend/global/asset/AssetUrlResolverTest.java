package com.example.metame_backend.global.asset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AssetUrlResolver 단위 테스트")
class AssetUrlResolverTest {

    private static final String BASE = "https://dxxxx.cloudfront.net";

    @Test
    @DisplayName("S3 키 앞에 CDN 주소를 붙인다")
    void keyIsPrefixedWithBaseUrl() {
        AssetUrlResolver resolver = new AssetUrlResolver(BASE);

        assertThat(resolver.resolve("monsters/png/SEESAW/1.png"))
                .isEqualTo("https://dxxxx.cloudfront.net/monsters/png/SEESAW/1.png");
    }

    @Test
    @DisplayName("기본 주소 끝의 슬래시와 키 앞의 슬래시는 한 번만 이어진다")
    void slashesAreNormalized() {
        AssetUrlResolver resolver = new AssetUrlResolver(BASE + "/");

        assertThat(resolver.resolve("/monsters/png/SEESAW/1.png"))
                .isEqualTo("https://dxxxx.cloudfront.net/monsters/png/SEESAW/1.png");
    }

    @Test
    @DisplayName("이미 http(s) URL이면 그대로 둔다")
    void absoluteUrlIsKept() {
        AssetUrlResolver resolver = new AssetUrlResolver(BASE);

        assertThat(resolver.resolve("https://example.com/a.png")).isEqualTo("https://example.com/a.png");
    }

    @Test
    @DisplayName("키가 없으면 null을 반환한다")
    void blankKeyReturnsNull() {
        AssetUrlResolver resolver = new AssetUrlResolver(BASE);

        assertThat(resolver.resolve(null)).isNull();
        assertThat(resolver.resolve("  ")).isNull();
    }

    @Test
    @DisplayName("기본 주소가 설정되지 않으면 키를 그대로 반환한다")
    void keyIsKeptWhenBaseUrlMissing() {
        AssetUrlResolver resolver = new AssetUrlResolver("");

        assertThat(resolver.resolve("monsters/png/SEESAW/1.png")).isEqualTo("monsters/png/SEESAW/1.png");
    }
}
