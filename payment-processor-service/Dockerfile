FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY pom.xml .
COPY common/ common/
COPY payment-processor-service/ payment-processor-service/
RUN ./mvnw -pl common,payment-processor-service -am package -DskipTests 2>/dev/null || \
    mvn -pl common,payment-processor-service -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/payment-processor-service/target/*.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
