FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x ./gradlew
RUN ./gradlew dependencies --no-daemon

COPY src ./src
RUN ./gradlew clean bootJar -x test --no-daemon

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# 루트 사용자가 아닌 일반 사용자로 실행 (UID 1000)
RUN addgroup -g 1000 appgroup && \
    adduser -u 1000 -G appgroup -s /sbin/nologin -D appuser

COPY --from=builder --chown=appuser:appgroup /app/build/libs/*.jar app.jar

ENV PORT=8080
EXPOSE 8080

# appuser로 컨테이너 실행 (root 권한 최소화)
USER appuser

ENTRYPOINT ["java", "-jar", "app.jar"]
