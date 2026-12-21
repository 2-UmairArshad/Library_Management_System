FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/lms-server-1.0.0.jar app.jar
RUN mkdir -p /app/backups
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
