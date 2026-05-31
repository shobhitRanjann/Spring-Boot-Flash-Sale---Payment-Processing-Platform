FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY pom.xml .
COPY common/ common/
COPY product-service/ product-service/
RUN ./mvnw -pl common,product-service -am package -DskipTests 2>/dev/null || \
    mvn -pl common,product-service -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/product-service/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
