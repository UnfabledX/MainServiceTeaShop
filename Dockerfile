# Builds the shop from source; CI runs the tests before this.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S teashop && adduser -S teashop -G teashop
WORKDIR /app
COPY --from=build /src/target/teashop.jar app.jar
USER teashop
# 8080: the site (behind nginx). 8081: actuator, for health checks and Prometheus only.
EXPOSE 8080 8081
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s \
  CMD wget -qO- http://localhost:8081/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
