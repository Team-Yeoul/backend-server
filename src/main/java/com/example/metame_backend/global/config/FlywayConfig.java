package com.example.metame_backend.global.config;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jpa.autoconfigure.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Slf4j
@Configuration
@ConditionalOnProperty(name = "spring.flyway.enabled", havingValue = "true", matchIfMissing = true)
public class FlywayConfig {

    /**
     * 이전에 실패한 마이그레이션(flyway_schema_history FAILED 항목)을
     * repair()로 제거한 뒤 migrate()를 실행한다.
     * spring.flyway.enabled=false로 Spring Boot 기본 Flyway 자동설정을 비활성화하고
     * 이 빈이 단독으로 Flyway를 제어한다.
     */
    @Bean(name = "flyway")
    public Flyway flyway(
            DataSource dataSource,
            @Value("${spring.flyway.locations:classpath:db/migration}") String[] locations,
            @Value("${spring.flyway.baseline-on-migrate:true}") boolean baselineOnMigrate,
            @Value("${spring.flyway.baseline-version:0}") String baselineVersion) {

        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(locations)
                .baselineOnMigrate(baselineOnMigrate)
                .baselineVersion(baselineVersion)
                .load();

        log.info("Flyway repair 실행 중 (실패한 마이그레이션 정리)...");
        flyway.repair();
        log.info("Flyway migrate 실행 중...");
        flyway.migrate();

        return flyway;
    }

    /**
     * entityManagerFactory가 flyway 빈 초기화 완료 후 생성되도록 보장한다.
     * Spring Boot 4에서 Flyway 자동설정이 제거되어 명시적으로 의존 관계를 설정한다.
     */
    @Bean
    public EntityManagerFactoryDependsOnPostProcessor entityManagerFactoryFlywayDependsOn() {
        return new EntityManagerFactoryDependsOnPostProcessor("flyway");
    }
}
