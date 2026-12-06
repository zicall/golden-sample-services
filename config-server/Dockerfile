#### Start of builder image
# ------------------------
# Builder stage to prepare application for final image
FROM eclipse-temurin:21-jre-jammy AS builder
WORKDIR /temp

# Fatjar location, but could be set to different location from command line
ARG JAR_FILE=target/config-server-*.jar

# Copy fat jar file to current image builder
COPY ${JAR_FILE} application.jar

# Extract the jar file layers
RUN java -Djarmode=layertools -jar application.jar extract

# Workaround to avoid Copy command failure when directory does not exist.
RUN if test ! -d ./snapshot-dependencies; \
then mkdir snapshot-dependencies && echo "Directory [snapshot-deps] created."; \
else echo "Directory [snapshot-deps] already exists."; fi

#### End of builder stage

#### Start of actual image
# ------------------------
# Build image based on LTS JDK 21 JRE image
FROM eclipse-temurin:21-jre-jammy

# Set image information, but could be set to different location from command line
ARG IMAGE_VERSION="3.0.0-SNAPSHOT"
ARG IMAGE_NAME="Config Server"
ARG MAINTAINER="backbase"

LABEL version=${IMAGE_VERSION} name=${IMAGE_NAME} maintainer=${MAINTAINER}

# Limiting security access to non-root user
RUN groupadd --system appgroup && useradd --system --gid appgroup --create-home nonroot

# Setting user to current created user
USER nonroot

# Set working directory to application folder
WORKDIR /home/nonroot/application

# Copy all layers from builder stage to current image
COPY --from=builder /temp/dependencies/ ./
COPY --from=builder /temp/snapshot-dependencies/ ./
COPY --from=builder /temp/spring-boot-loader/ ./
COPY --from=builder /temp/application/ ./

# Expose current server to port 8888
EXPOSE 8888

ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ShowCodeDetailsInExceptionMessages -XX:+UseG1GC -XX:+UseStringDeduplication"

# Run the application directly without a shell wrapper so env vars and SIGTERM pass straight to the JVM
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
