# ---- build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -Pproduction -DskipTests package

# ---- run ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /app/target/crypto-feed-*.jar app.jar
USER app
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
# Health: GET /actuator/health (wire this into your orchestrator's probe)
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Dvaadin.launch-browser=false -jar app.jar"]
