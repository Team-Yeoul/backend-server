package com.example.metame_backend.domain.counseling.infrastructure.embedding;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

/** 임베딩용 Bedrock 클라이언트. 리전은 ai.bedrock.region 하나만 따른다 (global 엔드포인트를 쓰지 않는다). */
@Configuration
public class BedrockRuntimeConfig {

    @Bean
    public BedrockRuntimeClient bedrockRuntimeClient(@Value("${ai.bedrock.region:ap-northeast-2}") String region) {
        return BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .build();
    }
}
