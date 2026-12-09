
# =========== STAGE 1 ==============
#      Build the application

FROM docker.io/library/gradle:jdk21-corretto AS build

WORKDIR /build

# Copy wrapper and build files

COPY gradlew gradlew
COPY build.gradle.kts settings.gradle.kts ./
COPY gradle/ gradle

# Copy source code

COPY src src
COPY media media

RUN chmod +x gradlew

# Build the application

RUN ./gradlew assemble --no-daemon

# ============= STAGE 2 =============
# 	Run the application

FROM docker.io/library/gradle:jdk21-corretto

WORKDIR /app

COPY --from=build /build/build/libs/*.jar app.jar

EXPOSE 8080

ARG PROFILE=postgres
ENV SPRING_PROFILES_ACTIVE=${PROFILE}

ENTRYPOINT ["java", "-jar", "app.jar"]



