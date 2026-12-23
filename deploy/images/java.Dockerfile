# One recipe for all Java services. "make images" builds the jars first, then one image for each service.
FROM docker:29.10.2-cli@sha256:cc8dfc3346c62e18fef4a763004e6a4a09edbe23c2796b5a531bc416fea27439 AS docker
FROM eclipse-temurin:25.0.5.1_2-jre-noble@sha256:e1f573688f5faf6da5726c0edc3a52bfd8b160f512532ba3aa5a37a79d5c9ffb AS base
# The Linux packages get their newest security fixes with every build.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*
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
# While a class loads, a virtual thread cannot let go of its carrier, and there is only one carrier for each CPU.
# If much work waits when a service starts, all carriers can wait for a class that a parked thread loads, for ever.
# With more carriers that thread always finds a free one.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+ExitOnOutOfMemoryError", \
  "-Djdk.virtualThreadScheduler.parallelism=64", "-jar", "service.jar"]

# The sandbox manager also needs the Docker client, because it starts containers.
FROM service AS sandbox-manager
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
