FROM maven:3.9.6-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
COPY eureka-server/pom.xml eureka-server/
COPY api-gateway/pom.xml api-gateway/
COPY user-service/pom.xml user-service/
COPY property-service/pom.xml property-service/
COPY room-service/pom.xml room-service/
COPY booking-service/pom.xml booking-service/
COPY notification-service/pom.xml notification-service/
COPY ai-recommendation-service/pom.xml ai-recommendation-service/
COPY ai-recommendation-service/src ai-recommendation-service/src
RUN mvn -pl ai-recommendation-service -am package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /workspace/ai-recommendation-service/target/ai-recommendation-service-1.0.0.jar app.jar
USER appuser
EXPOSE 8086
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 CMD wget -qO- http://localhost:8086/ || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
