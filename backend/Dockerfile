# Build stage: the Maven wrapper packages the Spring Boot jar (tests run in CI, not here).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
RUN sh ./mvnw -B -q -DskipTests package

# Run stage: JRE only. The platform sets PORT; the app reads it (server.port=${PORT:8080}).
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /src/target/event-booking-0.0.1-SNAPSHOT.jar app.jar
USER app
ENV PORT=8080
EXPOSE 8080
# C1-only JIT and a heap sized from the container limit shorten the cold start of a scale-to-zero container.
ENTRYPOINT ["java", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
