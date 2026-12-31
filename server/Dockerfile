# Built from the root of the repository: docker build -f server/Dockerfile .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew build.gradle.kts settings.gradle.kts gradle.properties ./
COPY gradle gradle
COPY core core
COPY server server
RUN ./gradlew :server:installDist -PserverOnly --no-daemon

FROM eclipse-temurin:21-jre
COPY --from=build /app/server/build/install/battle-server /app
# For hosts with 512 MB of memory and a slow processor.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
USER 1000
CMD ["/app/bin/battle-server"]
