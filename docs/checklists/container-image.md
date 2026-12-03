# Checklist: the container image

Manual test of [plan-container-image.md](../plan-container-image.md). Run the commands from
the root of the checkout, after `./mvnw -B package -DskipTests`.

## The image

- [ ] `scripts/build-image.sh` ends with *Built buggywuggy:local (BuggyWuggy <version>)*.
- [ ] `docker image inspect buggywuggy:local --format '{{.Config.User}} {{json .Config.Labels}}'`
      shows user 10001, the license AGPL-3.0-or-later, the version and the commit.
- [ ] The quick start of *Running in a container* in docs/installation.md, with
      `buggywuggy:local` instead of `ghcr.io/libreplan/buggywuggy:3.2` (and port 18099 if 8080
      is taken): the log shows the setup token; set up, add an issue with an attachment.
- [ ] `docker restart buggywuggy`: the issue and the attachment are still there (volume
      `buggywuggy-data`), and the log shows no new keys.
- [ ] `curl -s localhost:<port>/actuator/health/readiness` is UP; after
      `docker stop buggywuggy-db` it turns DOWN while `/actuator/health/liveness` stays UP;
      `docker start buggywuggy-db` and readiness is UP again.
- [ ] `docker run --rm buggywuggy:local secrets generate --format env` prints three keys.
- [ ] Clean up: `docker rm -f buggywuggy buggywuggy-db`, `docker volume rm buggywuggy-data buggywuggy-db`,
      `docker network rm buggywuggy`.

## The release workflow (on GitHub, at the next release)

- [ ] The run of the tag has the steps *Check the image* and *Publish the image* green.
- [ ] `ghcr.io/libreplan/buggywuggy` has the tags `X.Y.Z`, `X.Y`, `X` and `latest`, for
      linux/amd64 and linux/arm64. Make the package public once (package settings).
- [ ] `docker pull ghcr.io/libreplan/buggywuggy:X.Y.Z` without logging in works.

## Documentation

- [ ] **Help → Installation guide** has *Running in a container* with the tag table and the
      quick start, *Running on Kubernetes* under it uses the image, and *Monitoring* lists the
      liveness and readiness addresses.
