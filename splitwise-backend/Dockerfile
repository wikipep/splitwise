# syntax=docker/dockerfile:1.7

########## Stage 1 - build ##########
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Prima i soli POM: la cache delle dipendenze si invalida quando cambiano le dipendenze,
# non a ogni modifica del codice.
COPY pom.xml .
COPY domain/pom.xml                            domain/
COPY application/pom.xml                       application/
COPY adapters/adapter-persistence/pom.xml      adapters/adapter-persistence/
COPY adapters/adapter-rest/pom.xml             adapters/adapter-rest/
COPY adapters/adapter-security/pom.xml         adapters/adapter-security/
COPY adapters/adapter-notification/pom.xml     adapters/adapter-notification/
COPY bootstrap/pom.xml                         bootstrap/
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

COPY domain/src        domain/src
COPY application/src   application/src
COPY adapters          adapters
COPY bootstrap/src     bootstrap/src
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package

########## Stage 2 - estrazione dei layer ##########
FROM eclipse-temurin:21-jre-alpine AS extract
WORKDIR /app
COPY --from=build /workspace/bootstrap/target/splitwise-api.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

########## Stage 3 - runtime ##########
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app \
    && apk add --no-cache curl
WORKDIR /app

# Dal layer meno volatile al piu' volatile: a ogni deploy si ricopia solo l'ultimo.
COPY --from=extract --chown=app:app /app/extracted/dependencies/          ./
COPY --from=extract --chown=app:app /app/extracted/spring-boot-loader/    ./
COPY --from=extract --chown=app:app /app/extracted/snapshot-dependencies/ ./
COPY --from=extract --chown=app:app /app/extracted/application/           ./

USER app
EXPOSE 8080

# L'heap si dimensiona sui limiti del container, non sulla RAM dell'host.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
