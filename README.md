# BurnCheck

BurnCheck scans a student's AWS account with read-only access. It shows what is burning credits, flags security issues, estimates how long the remaining credits will last, and gives step-by-step fixes.

The source of truth is `CLAUDE.md` and `docs/`: [SPEC](docs/SPEC.md), [DESIGN](docs/DESIGN.md), [PROMPTS](docs/PROMPTS.md), [DECISIONS](docs/DECISIONS.md), [SECURITY](docs/SECURITY.md) and [ADRs](docs/adr/).

## Prerequisites

Java 21, Node 24 LTS (the exact version is in `.nvmrc`; `.node-version` holds the same value for fnm), pnpm (version pinned in `package.json`) and Docker. Check them with:

```bash
bash scripts/doctor.sh
```

Gradle comes through the wrapper (`./gradlew`), so you don't need to install it.

## Layout

```
apps/web/        Next.js app (App Router, TypeScript strict, Tailwind)
services/        Gradle modules: common, api, scanner, ai, notifier (skeletons: layer packages and Lambda entry points)
infra/           AWS CDK app in Java (dev stage, ap-south-1; not deployed)
buildSrc/        shared Gradle conventions (Java 21, Spotless, Lambda packaging)
docs/            spec, design system, build prompts, decisions, ADRs
brand/           logo and icons (source of truth)
scripts/         dev setup helpers
```

## Web

```bash
pnpm install                                        # once, from the repo root
pnpm --dir apps/web dev                             # http://localhost:3000
pnpm --dir apps/web build
pnpm --dir apps/web lint                            # ESLint + Prettier check
pnpm --dir apps/web typecheck
pnpm --dir apps/web test                            # Vitest
pnpm --dir apps/web exec playwright install chromium   # once
pnpm --dir apps/web test:e2e                        # Playwright
pnpm --dir apps/web format                          # Prettier write
```

The same scripts run from the root (`pnpm dev`, `pnpm lint`, and so on).

## Backend

```bash
./gradlew build                  # compile, test, spotlessCheck
./gradlew spotlessApply          # format Java and Gradle Kotlin scripts
./gradlew :services:api:bootRun  # API on http://localhost:8080 (no routes until prompt 11, so every path is a 404 problem response)
```

## Infra

Needs the CDK CLI (`npm i -g aws-cdk`) and AWS credentials for the dev account. Both commands are read-only.

```bash
cd infra
cdk synth --profile burncheck-dev         # builds the Lambda packages, writes templates to cdk.out/
cdk diff --all --profile burncheck-dev    # what a deploy would change
```

Never run `cdk deploy` or `cdk bootstrap` without an explicit go. Stacks (all `burncheck-dev-*`): `cicd` (GitHub OIDC deploy role), `ops` (budget, alerts topic), `data` (DynamoDB tables), `dsql` (Aurora DSQL cluster; not deployed yet, see docs/NOTES.md), `scan` (queue, scanner, kill switches), `app` (HTTP and WebSocket APIs, AI, notifier). See ADR 0003.

## CI

`.github/workflows/ci.yml` runs on every pull request:

- **web:** `pnpm lint`, `pnpm typecheck`, `pnpm test`
- **gradle:** `./gradlew build`

There are no AWS keys in CI. `.github/workflows/deploy-dev.yml` deploys the dev stage through GitHub OIDC; it only runs when started by hand from `main`.
