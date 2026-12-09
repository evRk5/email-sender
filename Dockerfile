# syntax=docker/dockerfile:1
FROM maven:3.9.16-eclipse-temurin-21-alpine AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
COPY --from=build /build/target/*.jar /app/app.jar
USER 10001:10001
EXPOSE 1003
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
