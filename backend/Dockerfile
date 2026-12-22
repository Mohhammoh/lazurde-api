FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package -DskipTests
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /build/target/einvoice-platform-*.jar app.jar
USER 10001
EXPOSE 8090
ENTRYPOINT ["java","-jar","app.jar"]
