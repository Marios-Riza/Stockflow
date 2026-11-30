FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip ca-certificates && rm -rf /var/lib/apt/lists/*
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN ./mvnw -B -ntp dependency:go-offline
COPY src src
RUN ./mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && groupadd --system stockflow && useradd --system --gid stockflow --home-dir /app stockflow
WORKDIR /app
COPY --from=build --chown=stockflow:stockflow /workspace/target/stockflow-0.0.1-SNAPSHOT.jar app.jar
USER stockflow
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
