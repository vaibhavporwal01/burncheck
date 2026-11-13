# 0001: Monorepo tooling

Date: 2026-11-13. Status: accepted.

## Context
BurnCheck has a TypeScript web app and several Java services plus a Java CDK app, all in one repo (layout in CLAUDE.md). Each side needs a build tool and shared formatting, without one ecosystem wrapping the other.

## Decision
- **Two builds side by side.** There is a pnpm workspace (`apps/*`) for JavaScript and a single Gradle build (`settings.gradle.kts`) for `services/*` and `infra`. Neither build drives the other, and CI runs them as separate jobs.
- **Gradle 8.14 via the wrapper**, with the distribution SHA-256 pinned in `gradle-wrapper.properties`. It is fully supported by Spring Boot 3, the decided API stack. Moving to Gradle 9 needs a new ADR.
- **Shared Java conventions in `buildSrc`** (`burncheck.java-conventions`) cover the Java 21 toolchain, `-Xlint:all -Werror`, JUnit Platform and Spotless. Versions live in `gradle/libs.versions.toml`.
- **Formatting:** google-java-format through Spotless for Java, ktlint for `*.gradle.kts`, and Prettier (with the Tailwind plugin) for the web app.

## Consequences
- Every module stays a one-line `build.gradle.kts` until it needs real dependencies.
- `-Werror` means new compiler warnings fail the build, so they get fixed early.
- Formatting is enforced in CI: `spotlessCheck` runs through `./gradlew build`, and `prettier --check` runs through `pnpm lint`.
