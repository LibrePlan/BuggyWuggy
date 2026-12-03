# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# The container image of BuggyWuggy (docs/installation.md, "Running in a container"). The
# release workflow (.github/workflows/release.yml) builds it for every version tag and publishes
# it as ghcr.io/libreplan/buggywuggy. The build context holds only buggywuggy.jar; to build it
# yourself from a jar: scripts/build-image.sh, or
#   cp buggywuggy-3.2.7.jar ctx/buggywuggy.jar
#   docker build -f container/Dockerfile -t buggywuggy:3.2.7 ctx/
FROM eclipse-temurin:25-jre

ARG VERSION=development
ARG REVISION=unknown
LABEL org.opencontainers.image.title="BuggyWuggy" \
      org.opencontainers.image.description="Open source, self-hosted issue tracker" \
      org.opencontainers.image.source="https://github.com/LibrePlan/BuggyWuggy" \
      org.opencontainers.image.documentation="https://github.com/LibrePlan/BuggyWuggy/blob/main/docs/installation.md" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}"

# An unprivileged user with a fixed uid (runAsUser and fsGroup on Kubernetes), group 0 so an
# arbitrary uid (OpenShift) can write the data directory too. The jar stays owned by root.
RUN useradd --system --uid 10001 --gid 0 --home-dir /var/lib/buggywuggy buggywuggy \
 && mkdir -p /var/lib/buggywuggy \
 && chown 10001:0 /var/lib/buggywuggy \
 && chmod 770 /var/lib/buggywuggy
COPY buggywuggy.jar /opt/buggywuggy/buggywuggy.jar

# Configuration comes from the environment; no template is written into the image.
ENV BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy \
    BUGGYWUGGY_CONFIG_GENERATE=false
WORKDIR /opt/buggywuggy
USER 10001
EXPOSE 8080
VOLUME ["/var/lib/buggywuggy"]
# The JVM takes at most 75% of the container's memory limit. Extra arguments, e.g.
# "secrets generate --format env", go to BuggyWuggy.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/opt/buggywuggy/buggywuggy.jar"]
