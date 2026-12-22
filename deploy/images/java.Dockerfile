# One recipe for all Java services. "make images" builds the jars first, then one image for each service.
FROM docker:29-cli AS docker
FROM eclipse-temurin:25-jre AS base
RUN useradd --uid 10001 --no-create-home provena
WORKDIR /app

# Spring can unpack its own jar. Libraries change rarely, so they get a layer of their own.
FROM base AS unpacked
ARG SERVICE
COPY services/${SERVICE}/target/${SERVICE}-*.jar service.jar
RUN java -Djarmode=tools -jar service.jar extract --layers --destination out

FROM base AS service
COPY --from=unpacked /app/out/dependencies/ ./
COPY --from=unpacked /app/out/spring-boot-loader/ ./
COPY --from=unpacked /app/out/snapshot-dependencies/ ./
COPY --from=unpacked /app/out/application/ ./
USER 10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+ExitOnOutOfMemoryError", "-jar", "service.jar"]

# The sandbox manager also needs the Docker client, because it starts containers.
FROM service AS sandbox-manager
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
