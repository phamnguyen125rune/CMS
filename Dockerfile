# Stage 1: Build JAR
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle

# gradlew in Git is mode 100644 (not executable)
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

COPY src ./src
RUN ./gradlew bootJar --no-daemon

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# bootJar produces a single executable JAR in build/libs/
COPY --from=build /app/build/libs/*.jar app.jar

EXPOSE 8080

# Render injects PORT (default 10000), while application.properties reads SERVER_PORT
ENTRYPOINT ["sh", "-c", "java -XX:MaxRAMPercentage=75.0 -Dserver.port=${PORT:-${SERVER_PORT:-8080}} -jar app.jar"]
