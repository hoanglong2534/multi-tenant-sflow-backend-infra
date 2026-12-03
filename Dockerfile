FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace
ARG SERVICE_MODULE
ARG PROCESS_MODULE
ENV MAVEN_OPTS="-Xmx1536m -XX:MaxMetaspaceSize=512m"

COPY pom.xml .
COPY libs/common/pom.xml libs/common/pom.xml
COPY services/auth-service/pom.xml services/auth-service/pom.xml
COPY services/org-service/pom.xml services/org-service/pom.xml
COPY services/form-service/pom.xml services/form-service/pom.xml
COPY services/workflow-service/pom.xml services/workflow-service/pom.xml
COPY services/ticket-service/pom.xml services/ticket-service/pom.xml
COPY process/mail-service/pom.xml process/mail-service/pom.xml
RUN test -n "${SERVICE_MODULE}${PROCESS_MODULE}" && \
    if [ -n "${SERVICE_MODULE}" ]; then \
      mvn -B -ntp -pl "services/${SERVICE_MODULE}" -am dependency:go-offline; \
    else \
      mvn -B -ntp -pl "process/${PROCESS_MODULE}" -am dependency:go-offline; \
    fi

COPY libs/common libs/common
COPY services services
COPY process process
RUN test -n "${SERVICE_MODULE}${PROCESS_MODULE}" && \
    if [ -n "${SERVICE_MODULE}" ]; then \
      mvn -B -ntp -pl "services/${SERVICE_MODULE}" -am -DskipTests package && \
      cp "/workspace/services/${SERVICE_MODULE}/target/${SERVICE_MODULE}-0.0.1-SNAPSHOT.jar" /workspace/app.jar; \
    else \
      mvn -B -ntp -pl "process/${PROCESS_MODULE}" -am -DskipTests package && \
      cp "/workspace/process/${PROCESS_MODULE}/target/${PROCESS_MODULE}-0.0.1-SNAPSHOT.jar" /workspace/app.jar; \
    fi

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /workspace/app.jar /app/app.jar

USER 10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
