# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# A container image of a BuggyWuggy release (docs/installation.md, "Running on Kubernetes").
# Put buggywuggy.jar of the release next to this file and build:
#   docker build -t registry.example.org/buggywuggy:3.2.3 .
FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 --home-dir /var/lib/buggywuggy buggywuggy \
 && mkdir -p /var/lib/buggywuggy && chown buggywuggy /var/lib/buggywuggy
COPY buggywuggy.jar /opt/buggywuggy/buggywuggy.jar

# Configuration comes from the environment; no template is written into the image.
ENV BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy \
    BUGGYWUGGY_CONFIG_GENERATE=false
WORKDIR /opt/buggywuggy
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/opt/buggywuggy/buggywuggy.jar"]
