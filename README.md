# BurnCheck

BurnCheck scans a student's AWS account with read-only access. It shows what is burning credits, flags security issues, estimates how long the remaining credits will last, and gives step-by-step fixes.

The source of truth is `CLAUDE.md` and `docs/`: [SPEC](docs/SPEC.md), [DESIGN](docs/DESIGN.md), [PROMPTS](docs/PROMPTS.md), [DECISIONS](docs/DECISIONS.md), [SECURITY](docs/SECURITY.md) and [ADRs](docs/adr/).

## Prerequisites

Java 21, Node 24+ (see `.node-version`), pnpm (version pinned in `package.json`) and Docker. Check them with:

```bash
bash scripts/doctor.sh
```

Gradle comes through the wrapper (`./gradlew`), so you don't need to install it.

## Layout

```
apps/web/        Next.js app (App Router, TypeScript strict, Tailwind)
services/        Gradle modules: common, api, scanner, ai, notifier (empty for now)
infra/           AWS CDK app in Java (empty for now)
buildSrc/        shared Gradle conventions (Java 21, Spotless)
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
./gradlew :services:api:bootRun  # after prompt 7
```

## Infra (after prompt 7)

```bash
cd infra && cdk synth && cdk diff   # never cdk deploy without an explicit go
```

## CI

`.github/workflows/ci.yml` runs on every pull request:

- **web:** `pnpm lint`, `pnpm typecheck`, `pnpm test`
- **gradle:** `./gradlew build`

There are no AWS credentials in CI yet. Deploys will use GitHub OIDC (prompt 7).
