FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY pom.xml .
COPY common/ common/
COPY order-service/ order-service/
RUN ./mvnw -pl common,order-service -am package -DskipTests 2>/dev/null || \
    mvn -pl common,order-service -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/order-service/target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
