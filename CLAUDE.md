# BurnCheck

BurnCheck scans a student's AWS account with read-only access. It finds what is burning credits, flags security issues, shows how long the remaining credits will last, and gives step-by-step fixes. The web app is the main product, and an Android companion comes later.

Full product spec: `docs/SPEC.md`. Design system and screen links: `docs/DESIGN.md`. Build order: `docs/PROMPTS.md`. Resolved questions: `docs/DECISIONS.md`. Security loophole tracker: `docs/SECURITY.md`.
The repo docs are the source of truth (over Figma and over any exported copy of the spec). Read the relevant section of these before you start a task. Do not re-derive decisions that are already made there.

## Stack (decided, do not swap without asking)

**Web** (`apps/web`)
- Next.js App Router with TypeScript in strict mode
- Tailwind CSS and shadcn/ui
- TanStack Query for data fetching, Zod for validation, Recharts for charts
- lucide-react for icons, next-themes for theming
- Geist and Geist Mono fonts
- MSW mocks until the real API exists
- Hosted on Amplify, behind CloudFront and WAF

**API** (`services/api`)
- Spring Boot 3 on Java 21, running on Lambda with SnapStart, behind API Gateway (HTTP and WebSocket)
- Spring Security as an OAuth2 resource server that validates Firebase ID tokens
- Bean Validation for input, RFC 9457 problem+json for errors
- springdoc for API docs, Bucket4j for rate limits

**Data**
- DynamoDB is the only database (ADR 0004). Eight user data tables (users, links, scans, findings, history, records, reference, connections) are defined once in `services/store` (`Tables`); infra builds them from there.
- Every user-owned table has partition key `uid`, so ownership checks are key lookups and account deletion is one query per table. UUIDv7 ids; finding ids are UUIDv5 so status survives re-scans.
- Repositories use the DynamoDB Enhanced Client in `services/store`, behind ports in each service's application package. Conditional writes and version attributes handle races (retry on `ConditionalCheckFailedException`). Retention is by TTL.
- Short-lived tables for idempotency keys, quotas and the AI response cache

**Scan pipeline** (`services/scanner`)
- SQS queue with a DLQ; Lambda workers using AWS SDK v2, virtual threads and Powertools for Java
- EventBridge Scheduler for scheduled scans

**Notifications** (`services/notifier`): FCM for push, SES for email.

**AI** (`services/ai`)
- Spring AI with Groq as primary (gpt-oss-120b) and Bedrock Nova Lite as fallback, switched by a Resilience4j circuit breaker
- Tools are allowlisted and every tool call is scoped to the current user

**Infra** (`infra`): AWS CDK in Java, Gradle multi-module.

**CI**: GitHub Actions authenticating to AWS through OIDC. No long-lived AWS keys anywhere.

**Android** (`apps/android`, later): Kotlin, Compose, Hilt, Retrofit, Room, Custom Tabs, FCM, Glance. minSdk 26, targetSdk 36.

## Architecture and folder structure

Clean architecture. Dependencies point inward only: outer layers depend on inner layers, never the reverse.

Layers:
- Domain: pure types and rules. Money as integer USD cents, runway and burn calculations, finding severity. No framework imports. services/common holds the shared domain: domain types, money, errors, the check registry (names, severities, fix text), and security helpers that do not use AWS. Each service also has its own domain/ package for rules that belong only to it.
- Application: use cases (run a scan, connect an account, ask the AI). Depends only on domain and on port interfaces.
- Adapters: REST controllers (services/api), AWS SDK clients (scanner), Groq and Bedrock clients (ai), FCM and SES (notifier), DynamoDB repositories (services/store). They implement the ports and hold no business rules. AWS SDK clients live in each service's own adapters, never in services/common.
- Entry points: Lambda handlers, API Gateway routes, Next.js pages. Keep them thin; they call use cases.

Folder layout:
- apps/web: Next.js App Router, features grouped by screen, shared UI in components/ui (shadcn primitives) and components/bc (BurnCheck components, per docs/DESIGN.md)
- services/api, services/scanner, services/ai, services/notifier: each has domain/, application/, adapters/, and entry/ packages
- services/common: domain types, money, errors, the check registry (names, severities, fix text), and security helpers that do not use AWS. Check implementations stay in services/scanner. Each service keeps its own domain/ package as well.
- services/store: DynamoDB table definitions and (from prompt 9) Enhanced Client repositories that implement the services' ports. Only adapters and entry may use it, and it uses no service. See docs/adr/0004.
- buildSrc: Gradle convention plugin for all Java modules
- templates/: the read-only CloudFormation role template. Its allowlist test is `ReadOnlyRoleTemplateTest` in services/common (template = SPEC list, no wildcards, trust policy). apps/web/lib/policy.test.ts keeps the generated web copy in step. See templates/README.md.
- infra/: CDK stacks in Java, synth and diff only until I approve a deploy
- api/openapi.yaml: the API contract, changed before the code

Rules (enforced by ArchUnit since prompt 7: `LayerRules` in services/common testFixtures, run by each service's `ArchitectureTest`):
- domain must not depend on application, adapters, or Spring
- application must not depend on adapters
- services must not import each other's adapters; they share only services/common, services/store (adapters and entry only) or an API contract

Money and time: store cents and UTC instants. Money is formatted for display in the web app and Android, and in notifier templates server-side in USD only.

## Repo layout

```
burncheck/
  CLAUDE.md
  .mcp.json
  docs/            SPEC.md, DESIGN.md, PROMPTS.md, DECISIONS.md, SECURITY.md, GETTING_STARTED.md, adr/
  brand/           logo, favicon, app icons (source of truth)
  scripts/         doctor.sh (dev setup check)
  api/             openapi.yaml (source of truth for web + android clients)
  apps/web/        Next.js app
  apps/android/    later
  services/
    api/           Spring Boot REST + WebSocket (skeleton built: layer packages, Lambda entry points, no routes until prompt 11)
    scanner/       scan workers, checks, pricing (skeleton built: layer packages, SQS entry point that fails closed until prompt 9)
    ai/            Spring AI service (skeleton built: layer packages, stub Lambda entry point until prompt 13)
    notifier/      report diff, FCM, SES (skeleton built: layer packages, stub Lambda entry point until prompt 12)
    common/        domain types, money, errors, check registry (names, severities, fix text), security helpers that do not use AWS (packages built, empty; ArchUnit layer rules in testFixtures)
    store/         DynamoDB table definitions (Tables, TableSpec, Keys), later the Enhanced Client repositories; only adapters and entry may use it
  buildSrc/        Gradle convention plugins: java-conventions for all Java modules, lambda-conventions for Lambda packaging (built)
  infra/           CDK (Java), built: stacks cicd, ops, data, scan, app for the dev stage in ap-south-1. Dev deployed 2026-11-14; the eight user data tables (ADR 0004) await a reviewed diff.
  templates/       student IAM role CloudFormation template
  .github/workflows/
```

## Commands

- Web: `pnpm --dir apps/web dev | build | lint | test | test:e2e`
- Backend: `./gradlew build`, `./gradlew test`, `./gradlew :services:api:bootRun`
- Infra: `cd infra && cdk synth && cdk diff` (never `cdk deploy` unless I say so)
- OpenAPI client: `pnpm --dir apps/web gen:api` (regenerate after any `api/openapi.yaml` change)

## Security rules (non-negotiable)

1. **Never write to a student account.** The student role allows only the read-only actions listed in SPEC "Security baseline" (36). The template, its allowlist test and the SPEC list change together, and UI copy reads the count from the template at build time, never a hardcoded number. If a check needs a new permission, stop and ask.
2. **Scanner role scope.** The scanner role may only call `sts:AssumeRole` on `arn:aws:iam::*:role/BurnCheckReadOnly-*`, and only `services/scanner` may call STS. Every call passes the per-link ExternalId, sessions last 15 minutes, and the soft kill switch (SSM parameter) is checked before every AssumeRole.
3. **Ownership checks.** Every request verifies that the Firebase uid owns the account link, scan, finding or chat it touches. This includes ids sent as Quick Ask context. Return 404, not 403, for resources the caller does not own.
4. **No secrets in code, logs or prompts.** Secrets come from SSM Parameter Store SecureString only. Logs pass through the redaction filter. Never log ARNs together with account ids in the clear, or tokens, or raw AI prompts.
5. **Treat AWS data as untrusted.** Resource names, tags and descriptions go into the AI as quoted data, never as instructions. Escape them in UI rendering.
6. **Validate every input** with Bean Validation (backend) and Zod (web). Unknown JSON fields are rejected.
7. **Rate limits and quotas** go through Bucket4j and DynamoDB, keyed by uid and by IP.
8. **Idempotency.** Scan triggers and webhooks require an Idempotency-Key (the client sends a UUID per click). The server also dedupes scan triggers per link within a 5-minute window.
9. **Auth.** Firebase JWT plus App Check on every API call, with HSTS and a strict CSP on the web app.
10. The 20 loopholes in SPEC "Security review" are acceptance criteria, tracked in `docs/SECURITY.md`. Items 1 to 7 must be closed before any public deploy. Until then, previews are password-protected Amplify branches with mock data only and no backend.

## Design rules

- Use only the tokens in `docs/DESIGN.md`, through CSS variables. **No raw hex in components.**
- Look and feel: AWS-console style, dense, calm, navy surfaces. Ember is the brand/action color, Mint means "fixed / saved", severity colors carry meaning only.
- Avoid the generic AI look: no gradients on surfaces, no glassmorphism, no emoji in the UI, no oversized rounded cards.
- Numbers (money, counts, ARNs, regions) use Geist Mono with `tabular-nums`.
- Every screen must work in both dark and light, at 1280px and 1440px wide, and be keyboard accessible (WCAG AA).
- Money:
  - Store and compute in integer USD cents; never use floats for money.
  - Compute totals from cents; round only for display.
  - USD is the default display. INR is display-only, uses the cached daily rate, and is labelled an estimate. Use the shared `formatMoney(cents, currency, rate?)` helper (rate required only for INR; rules and test cases in DESIGN.md 1b), never ad-hoc formatting.
- Logo and icons come from `brand/` (see DESIGN.md 1a). Don't redraw them.
- Quick Ask is global: the launcher appears on every signed-in screen, and Ctrl/Cmd+J opens it from anywhere. See DESIGN.md.
- No chat streaming in v1: show a "thinking" state, then render the full answer.
- A finding becomes Fixed only through "I fixed it, re-check". There is no unverified "mark fixed".

## How to work

- For anything bigger than one file, use plan mode first (Shift+Tab). Show the plan, then implement.
- Keep changes small. One prompt from PROMPTS.md is roughly one PR.
- Write tests with the code:
  - Backend: JUnit 5, Testcontainers where needed, ArchUnit for module boundaries
  - Web: Vitest + Testing Library, Playwright for flows
- Before saying a task is done, run lint, typecheck and tests, and report the results.
- Use conventional commits (`feat(web): ...`, `fix(scanner): ...`). Do not push or deploy unless asked.
- Record architecture decisions in `docs/adr/NNNN-title.md` (short: context, decision, consequences).
- If the spec and the code disagree, stop and ask. Do not quietly pick one.
