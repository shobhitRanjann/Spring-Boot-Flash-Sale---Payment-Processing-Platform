FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY pom.xml .
COPY common/ common/
COPY payment-service/ payment-service/
RUN ./mvnw -pl common,payment-service -am package -DskipTests 2>/dev/null || \
    mvn -pl common,payment-service -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/payment-service/target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
