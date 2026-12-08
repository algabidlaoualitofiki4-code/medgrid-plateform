FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
RUN apk add --no-cache gcompat libstdc++
WORKDIR /workspace
COPY pom.xml .
COPY contracts ./contracts
COPY services/telemetry-service ./services/telemetry-service
RUN mvn -pl services/telemetry-service -am clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S medgrid && adduser -S medgrid -G medgrid
COPY --from=build /workspace/services/telemetry-service/target/*.jar app.jar
USER medgrid
EXPOSE 8084
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
