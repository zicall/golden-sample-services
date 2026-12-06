FROM eclipse-temurin:21-jre-jammy

ARG SERVICE_NAME
ARG ARTIFACT_VERSION=3.0.0-SNAPSHOT

LABEL org.opencontainers.image.title="Backbase Golden Sample - ${SERVICE_NAME}" \
      org.opencontainers.image.version="${ARTIFACT_VERSION}" \
      org.opencontainers.image.source="https://github.com/Backbase/golden-sample-services"

RUN groupadd --system appgroup && useradd --system --gid appgroup --create-home appuser

WORKDIR /app

COPY --chown=appuser:appgroup ${SERVICE_NAME}/target/${SERVICE_NAME}-${ARTIFACT_VERSION}.jar /app/app.jar

USER appuser

EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

HEALTHCHECK --interval=15s --timeout=5s --start-period=35s --retries=10 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
