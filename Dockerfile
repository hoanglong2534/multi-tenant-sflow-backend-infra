FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace
COPY pom.xml .
COPY libs/common/pom.xml libs/common/pom.xml
COPY services/auth-service/pom.xml services/auth-service/pom.xml
COPY services/org-service/pom.xml services/org-service/pom.xml
COPY services/form-service/pom.xml services/form-service/pom.xml
COPY services/workflow-service/pom.xml services/workflow-service/pom.xml
COPY services/ticket-service/pom.xml services/ticket-service/pom.xml
COPY services/rag-service/pom.xml services/rag-service/pom.xml
RUN mvn -B -ntp dependency:go-offline

COPY libs/common libs/common
COPY services services
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre

ARG SERVICE_MODULE
WORKDIR /app
RUN test -n "${SERVICE_MODULE}"
COPY --from=build /workspace/services/${SERVICE_MODULE}/target/${SERVICE_MODULE}-0.0.1-SNAPSHOT.jar app.jar

USER 10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
