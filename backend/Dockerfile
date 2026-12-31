# syntax=docker/dockerfile:1
# ---- build stage ----
FROM maven:3.9-eclipse-temurin-21 AS build

COPY --from=jwt-common . /jwt-common

WORKDIR /build
COPY pom.xml .
COPY src ./src

RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -f /jwt-common/pom.xml install -DskipTests && \
    mvn -B package -DskipTests

# ---- run stage ----
FROM eclipse-temurin:21
COPY --from=build /build/target/*.jar app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
