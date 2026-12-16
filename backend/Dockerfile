# =========== STAGE 1 ==============
#      Build the application

FROM docker.io/library/gradle:8.9.0-jdk21 AS build

WORKDIR /build

# Copy build scripts first so dependencies are cached in their own image layer
COPY build.gradle.kts settings.gradle.kts ./
RUN gradle dependencies --no-daemon

# Copy source code and build only the executable Spring Boot JAR
COPY src src
RUN gradle bootJar --no-daemon

# ============= STAGE 2 =============
# 	Run the application

FROM docker.io/library/eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /build/build/libs/*.jar app.jar

EXPOSE 8080

ARG PROFILE=postgres
ENV SPRING_PROFILES_ACTIVE=${PROFILE}

ENTRYPOINT ["java", "-jar", "app.jar"]
