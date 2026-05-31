FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY pom.xml .
COPY common/ common/
COPY gateway-service/ gateway-service/
RUN ./mvnw -pl common,gateway-service -am package -DskipTests 2>/dev/null || \
    mvn -pl common,gateway-service -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/gateway-service/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
