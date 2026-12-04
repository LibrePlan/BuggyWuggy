# Plan: an official container image

Status: done, released in 3.4.0 (2026-12-04). Branch: `plan/container-image` (on top of `plan/s3-storage`). The
small step after [plan-s3-storage.md](plan-s3-storage.md): with configuration from the
environment and attachments in S3, BuggyWuggy runs on Kubernetes without a volume; what was
missing is an image to run.

## Decisions (2026-12-03)

- Published on GitHub Container Registry as `ghcr.io/libreplan/buggywuggy`, by the existing
  release workflow on GitHub Actions (`.github/workflows/release.yml`), with the `GITHUB_TOKEN`
  of the run: no other secret, nothing on Forgejo.
- Tags per release `X.Y.Z`, `X.Y`, `X` and `latest`; amd64 and arm64.

## As built

- `container/Dockerfile` (was `docs/kubernetes/Dockerfile`): Eclipse Temurin 25 JRE, the
  release jar only, uid 10001 with group 0 (also for an arbitrary uid on OpenShift), data in
  `/var/lib/buggywuggy` (a volume), no configuration template, heap at most 75% of the memory
  limit, OCI labels with license AGPL-3.0-or-later, version and commit.
- Release workflow: after the GitHub release, it builds the image of exactly that jar, checks on
  the runner that it runs BuggyWuggy (`secrets generate --format env`), and pushes it for both
  platforms with provenance and an SBOM.
- `scripts/build-image.sh [jar] [tag]`: the same image from a local jar, with the same check.
- Health groups for Kubernetes: `/actuator/health/liveness` (the application only) and
  `/actuator/health/readiness` (also the database); the examples use them.
- Docs: *Running in a container* in installation.md (tags, a quick start with Docker), with
  *Running on Kubernetes* under it; the examples use the image.
- Checklist: [checklists/container-image.md](checklists/container-image.md).

## After the first release with an image

- GitHub makes a new package private: once, under the package settings of LibrePlan, make
  `buggywuggy` public and check that it is linked to the repository.
