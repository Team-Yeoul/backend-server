package com.example.metame_backend.domain.counseling.infrastructure.embedding;

import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.application.service.BatchEmbeddingWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 전체 스프링 컨텍스트에서 임베딩 빈이 연결되는지 확인한다.
 * 설정 값은 테스트 리소스가 메인 application.yml을 가리므로, 메인 파일을 직접 읽어서 검증한다.
 */
@SpringBootTest
class CounselingEmbeddingWiringTest {

    // 테스트 설정은 ai.provider=stub이라 리포트 AI 프로바이더 빈이 없다. 기동용으로만 Mock을 둔다.
    @MockitoBean com.example.metame_backend.domain.report.application.port.out.ReportAIPort reportAIPort;

    @Autowired TextEmbeddingPort embedding;
    @Autowired BatchEmbeddingWorker worker;

    @Test
    void bedrockAdapterIsTheActiveEmbeddingPort() {
        assertThat(embedding).isInstanceOf(BedrockTextEmbeddingAdapter.class);
        assertThat(embedding.dimension()).isEqualTo(1024);
        assertThat(worker).isNotNull();
    }

    @Test
    void mainConfigUsesTheSameRegionModelAndMigrationDimension() throws Exception {
        Map<String, Object> root;
        try (InputStream in = Files.newInputStream(Path.of("src/main/resources/application.yml"))) {
            root = new Yaml().load(in);
        }
        Map<String, Object> ai = (Map<String, Object>) root.get("ai");
        Map<String, Object> embeddingConfig = (Map<String, Object>) ai.get("embedding");
        Map<String, Object> bedrock = (Map<String, Object>) ai.get("bedrock");

        // 모델 ID와 차원은 기본값(placeholder의 ':' 뒤)으로 검증한다
        assertThat(String.valueOf(embeddingConfig.get("model-id"))).contains("amazon.titan-embed-text-v2:0");
        assertThat(String.valueOf(embeddingConfig.get("dimension"))).contains("1024");
        // 리전은 bedrock 설정과 같은 ap-northeast-2 기본값을 쓴다 (global 엔드포인트 아님)
        assertThat(String.valueOf(bedrock.get("region"))).contains("ap-northeast-2");
    }

    @Test
    void workerPollsPendingBatchesOnASchedule() throws NoSuchMethodException {
        Method poll = BatchEmbeddingWorker.class.getMethod("embedPendingBatches");
        Scheduled scheduled = poll.getAnnotation(Scheduled.class);
        assertThat(scheduled).isNotNull();
        assertThat(scheduled.fixedDelayString()).contains("ai.embedding.worker-delay-ms");
    }
}
