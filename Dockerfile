# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk-alpine AS construcao
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    sh mvnw -B -q package -DskipTests -Dspotless.check.skip -Dcheckstyle.skip -Djacoco.skip \
    && java -Djarmode=tools -jar target/turno-api-*.jar extract --layers --launcher --destination extraido

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S turno && adduser -S -G turno turno
WORKDIR /app
COPY --from=construcao /app/extraido/dependencies/ ./
COPY --from=construcao /app/extraido/spring-boot-loader/ ./
COPY --from=construcao /app/extraido/snapshot-dependencies/ ./
COPY --from=construcao /app/extraido/application/ ./
USER turno
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=5 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
