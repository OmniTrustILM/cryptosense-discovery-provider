# Build stage
FROM maven:3.10.3-eclipse-temurin-21 AS build

COPY src /home/app/src
COPY pom.xml /home/app

COPY docker /home/app/docker
RUN mvn -f /home/app/pom.xml clean package

# Package stage
FROM eclipse-temurin:21.0.13.1_2-jre-alpine

LABEL org.opencontainers.image.authors="ILM <ilm@omnitrust.com>"

# Pick up Alpine security fixes published after the base image was built. The workflows pass a new
# value for every run, so that a cached layer is not reused
ARG APK_UPGRADE_RUN
RUN apk --no-cache upgrade

# add non root user cryptosense-discovery-provider
RUN addgroup --system --gid 10001 cryptosense-discovery-provider && adduser --system --home /opt/cryptosense-discovery-provider --uid 10001 --ingroup cryptosense-discovery-provider cryptosense-discovery-provider

COPY --from=build /home/app/docker /
COPY --from=build /home/app/target/*.jar /opt/cryptosense-discovery-provider/app.jar

WORKDIR /opt/cryptosense-discovery-provider

ENV PORT=8080
ENV DB_SCHEMA=cryptosense
ENV JDBC_URL=
ENV JDBC_USERNAME=
ENV JDBC_PASSWORD=
ENV JAVA_OPTS=

USER 10001

ENTRYPOINT ["/opt/cryptosense-discovery-provider/entry.sh"]
