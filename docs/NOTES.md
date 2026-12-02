# Build notes

One short entry per PROMPTS.md prompt: what was built, what was skipped, open questions.

## Prompt 1: API contract

- Built `api/openapi.yaml` (OpenAPI 3.1, linted with Redocly in CI). It uses problem+json, UUID ids, cursor pages, integer cents and `additionalProperties: false`. Added `gen:api` (openapi-typescript), which writes `apps/web/lib/api/schema.d.ts`, a typed `openapi-fetch` client, and a CI check that fails if the generated types drift.
- Additions not in the SPEC API table: `GET/DELETE /me` for "auth/session" (GET creates the user record on first call); `/plans` for "Save as plan"; `PATCH /act-now/{id}/steps/{stepId}` so ticked steps sync to Android; `GET /ai/conversations/{id}` so Quick Ask and the full Ask page can share a conversation; `/admin/overview|users|wrong-reports` (non-admins get 404).
- Assumptions to confirm: recheck is synchronous and, like teardown and the callback, requires an Idempotency-Key (treated as a scan trigger or webhook). Chat requires `linkId`, and `context: null` means the user removed the chip. There is no un-snooze endpoint. `DELETE /links/{id}` returns 204, and the response for "role still exists" is unspecified.
- Open: the stack's auto-connect callback must send an Idempotency-Key, so the template's custom resource has to generate one (prompt 11; moved from prompt 8, DECISIONS #41).

## Prompt 2: Tokens, theme, base components

- Built the DESIGN.md tokens as CSS variables (dark and light, plus a `.light` scope), mapped to Tailwind v4 (`@theme inline`) and to shadcn variable names. Also built the type scale (`text-heading-l` and so on), radii, next-themes (class, default dark, system on) and Geist fonts. Components: Logo/Mark (from `brand/mark.svg`), Button (5 variants × md/lg = the 7 Figma buttons), SeverityBadge, NavItem, StatCard, DataTable (keyboard sortable), EmptyState, Toast (sonner), Dialog (Radix), CurrencyToggle (per-user persisted zustand store), and `Money` with an INR hover tooltip. `lib/money.ts` covers all DESIGN.md 1b cases. The `/dev/components` page shows both themes.
- Docs over Figma, as CLAUDE.md requires: Figma's Mint button is soft (mint-soft background, mint text) but DESIGN.md says `mint/solid` + `text/on-brand`, so it's solid. Figma icons are 2px stroke and nav icons 18px; DESIGN.md says 1.75 stroke and 20px in nav. **Please confirm which you want for the Mint button.**
- shadcn CLI not run: the components are written by hand in the shadcn style (cva, Radix, `cn`), which avoids pulling in its default palette. Guard tests: no raw hex in `components/` and `app/`, and the `public/` brand files must be byte-identical to `brand/`.
- `formatMoney(0, 'USD')` renders `$0` (balance: `$0.00`). DESIGN.md didn't specify. INR is unavailable until `GET /fx/usd-inr` is wired in prompt 4.

## Prompt 3: App shell, Quick Ask, Landing

- Built the signed-in shell (`/app/*` and `/admin`), matching Figma 12:786 at 1280 and 1440 in both themes. Sidebar: logo, account switcher with a masked account id, nav, credits runway card, and an account menu with the Dark/Light/System theme toggle. Top bar: breadcrumb, scan status, currency toggle, region selector, search (`/` focuses it), Scan now (an Idempotency-Key per click, toast mock) and the bell. Quick Ask follows DESIGN.md 6: launcher everywhere except `/app/ask`, Ctrl/Cmd+J, a 420px Radix dialog (focus trap, Esc, focus back on the launcher), a removable context chip (sends `context: null`), page-aware suggestions, a "thinking" state, and a mock full answer after 800 ms. The conversation lives in a store that the Ask page will reuse. The Landing page follows Figma 14:671. Placeholder pages fill the nav routes until prompts 4 and 5.
- Tests: 53 Vitest tests (shortcut, Esc and focus return, Shift+Enter, null context, text-only rendering of AI output, route-to-context mapping) and 7 Playwright tests (shortcut, focus trap, Open full chat, theme toggle and persistence, System theme). CI now has a `web-e2e` job.
- Docs over Figma: the panel uses `bg/raised` (Figma: surface). Landing prices go through `formatMoney` (`$73/mo`, not `$73.00`). The landing copy leaves out the permission count: Figma says "30 actions", SPEC says 36, and rule 1 says it must be read from the template, which arrives in prompt 8. Prompt 8 should add the count back from the template. The runway card colour follows SPEC thresholds (blue when ok, amber under 14 days, red under 7). Figma shows 28 days in amber.
- Skipped or deferred: "Add an AWS account" is disabled until `/connect` (prompt 6). Landing "Docs", "Privacy" and "Terms" links are left out until those pages exist (prompt 16). "Scanner source on GitHub" only shows when `NEXT_PUBLIC_SOURCE_URL` is set. Chat goes through a swappable `chatTransport` that calls the mock directly; prompt 4 moves it onto MSW.

## Prompt 4: Core screens on mocks

- MSW 3 serves every endpoint from `api/openapi.yaml` out of one stateful in-memory fixture database (`lib/mocks`). The browser worker runs only inside the signed-in shell (the landing page stays static), and Vitest uses the node server. Fixtures: 1 account, 14 findings (10 open across all severities, 1 snoozed, 3 fixed), 40 resources in 3 regions plus global, runway and history, with totals that add up in integer cents ($148.37/mo). TanStack Query hooks sit on the typed `openapi-fetch` client, and the shell, FX rate and Quick Ask now use them.
- Screens: Home (score ring, burn with day-over-day change, runway, $ saved, critical banner, findings with category tabs and sort, burn by service, regions, CSV export with formula escaping). Finding detail (cost, fix steps with copyable console paths and "review before running" CLI blocks, "I fixed it, re-check" as the only path to Fixed, "Mark as expected" with a Zod-validated reason, "Report a wrong finding", details, related findings). Inventory (service and region filters, top-bar region scope, `?q=` search, server-side sort, load more). Each has loading, empty and error states. 85 Vitest and 9 Playwright tests, including the fix loop end to end.
- Contract change: `GET /inventory` gained an optional `q` (the top-bar search target). Two infrastructure fixes: `openapi-fetch` now looks `fetch` up per call (it captured fetch before MSW patched it), and `msw/browser` loads via `next/dynamic({ ssr: false })` because it has no Node build.
- Docs over Figma / skipped: the Learn card on Finding detail is v2 (DECISIONS #13). Inventory is a flat list; "Group by project" is prompt 5, and the projects endpoint is already mocked. The default Home sort puts a critical finding first even at $0 (as in Figma), then sorts by $/month. On narrow widths and detail pages the top-bar scan status collapses to its dot to make room for the breadcrumb.
- Open: Export report downloads a CSV of open findings. SPEC doesn't define the format, so tell me if you want PDF. The "Act now" and "Teardown check" links go to placeholders until prompt 5.

## Prompt 5: Remaining app screens

- Built Plan (tutorial cost preview: link or steps, Zod-validated; cost if left running, 3-hour session cost, confidence, per-resource $/hour from integer cents, cheaper options, cleanup order, Save as plan, Check my cleanup). Ask (full chat sharing the Quick Ask conversation; citations; in-app actions only after a confirm tap; tool-call and provider panel; daily quota). Teardown (safe delete order, per-item re-check, All clean badge). Act now (curated steps saved via PATCH; ticking never resolves, re-check does). History (Recharts credits runway with dashed projection to the run-out date, burn-rate step chart, tooltips, data table view, fixed and verified timeline). Settings (accounts with guided disconnect, autosaved alerts, display currency and theme synced to the API, data export, typed-confirm account deletion). Admin (behind the `isAdmin` flag; users, scan failures, AI spend vs cap, wrong-finding queue, kill switch status). Inventory "Group by project" (`?view=projects`). One commit per screen. 111 Vitest and 9 Playwright tests.
- Contract changes (additive): `ChatMessage.trace` (tool calls, provider, model, number check) and `ChatResponse.quota`, for the Ask transparency panel in Figma 13:757. Mocks added preview, plans, teardown, act now, settings, admin, a second link in `access_lost`, and DELETE /links and /me.
- Docs over Figma: Plan drops the "Against your credits" runway cell (DECISIONS #5). History adds the credits runway chart (Figma shows only burn rate) and uses API ranges 30d/90d/12m instead of 7/30/90 days. Settings and Landing omit the permission count (rule 1, until prompt 8). Toggles are ember, not Figma's mint (mint = fixed/saved). Admin has no "Trigger kill switch" button: it's a runbook step (DECISIONS #10), so the page shows status only. Learn cards are skipped (v2). Prompts 5's frames were built from Figma screenshots plus the existing tokens and components, to save the MCP budget.
- Not done or open: prompt 5's text asks to stop after each screen for review. Per your instruction I kept going, but each screen is a separate commit for review. Teardown "Fix steps" links to the finding instead of a console URL. "Add account" stays disabled until Connect AWS (prompt 6). Admin scan counts are last 7 days, because `AdminOverview` has no "scans today".

## Firebase config (before prompt 6)

- Firebase project `burn-check`: Google sign-in enabled, `localhost` authorized, App Check registered for the web app `burncheck-web` with reCAPTCHA Enterprise (Fraud Defense). **App Check enforcement stays off** in the Firebase console for now. Turn it on only once the web app sends tokens and the API verifies them (prompt 6 client, prompt 11 server). Turning it on early would block every request.
- Real values live in `apps/web/.env.local` (git-ignored). `apps/web/.env.example` has placeholders and is the only env file committed (`apps/web/.gitignore` now allows it).

| Key | What it is |
|---|---|
| `NEXT_PUBLIC_FIREBASE_API_KEY` | Firebase web API key. Public by design: it identifies the project, not a secret. Restrict it to our domains in Google Cloud before launch. |
| `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN` | Domain used for the Google sign-in redirect/popup. |
| `NEXT_PUBLIC_FIREBASE_PROJECT_ID` | Firebase project id. The API checks the ID token's `aud` claim against it. |
| `NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET` | Part of the standard web config. BurnCheck doesn't use Firebase Storage. |
| `NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID` | Used by FCM web push (notifications, prompt 12). |
| `NEXT_PUBLIC_FIREBASE_APP_ID` | Identifies the web app inside the project. |
| `NEXT_PUBLIC_RECAPTCHA_SITE_KEY` | reCAPTCHA Enterprise site key used by App Check on the web. |
| `NEXT_PUBLIC_API_MOCKING` (optional) | `disabled` turns off MSW and calls the real API. Mocks are on by default. |
| `NEXT_PUBLIC_API_BASE_URL` (optional) | API base URL. Defaults to `/v1`. |
| `NEXT_PUBLIC_SOURCE_URL` (optional) | Shows "Scanner source on GitHub" on the landing page when set. |

- All of these are `NEXT_PUBLIC_*`, so they ship in the browser bundle and must never hold secrets. Server-side secrets go in SSM Parameter Store (CLAUDE.md rule 4).

## Prompt 6: Sign-in, Connect AWS, first scan, setup guide

- Built Firebase Google sign-in (popup, redirect fallback, safe `next=`), App Check on the client (enforcement still off), the `/app` and `/connect` auth gate, sign-out that clears cached data. A nonce CSP in `proxy.ts` plus hardening headers (ADR 0002). The read-only role template with an allowlist test and generated policy JSON; UI copy reads "36" from it. Connect AWS on mocks (pending link, quick-create link, auto-connect polling, 12-digit fallback with one generic error). First scan with a `ScanProgressSource` interface and a mock timer source (two regions fail once and retry). The setup guide drawer with CloudFormation and Manual IAM tabs. 159 Vitest and 21 Playwright tests.
- Contract changes: `Link.scannerRoleArn` (for the manual trust policy) and a mocked `GET /scans/{id}`.
- Docs over Figma: the Manual IAM tab uses a custom trust policy and ends at the 12-digit account ID fallback (DECISIONS #29); Figma 29:2012 still shows "Another AWS account" and "paste the role ARN". The setup guide says "36 read-only actions" from the template, not Figma's "30". The CloudTrail hint says the session name starts with `burncheck-` instead of a made-up full name.
- Fixed along the way: MSW's worker now starts once per page; a second `worker.start()` after client navigation from `/app` to `/connect` never resolved and left the page blank.
- Google sign-in on localhost verified end to end (2026-11-14): sign-in works, the App Check token is attached to the `accounts:lookup` request, and there are no CSP errors.
- Brave shows "requestStorageAccess: Permission denied" from the reCAPTCHA iframe. It is harmless (Brave blocks third-party storage). Use Chrome for clean testing.
- Open: Figma frames still to update by hand: 29:2012 / 29:2500 manual steps, plus the earlier runway and permission-count nodes.

## Prompt 7: Backend skeleton and infra

- Region is `ap-south-1` (DECISIONS #31). Both checks passed on 2026-11-14: DSQL answered `list-clusters` (DSQL was later dropped, ADR 0004), and Bedrock lists `apac.amazon.nova-lite-v1:0`.
- Built the five Gradle modules. Each service has `domain/`, `application/`, `adapters/` and `entry/` packages under `com.burncheck.<service>`. ArchUnit layer rules are shared from `services/common` testFixtures and run in every service, with a self-test that proves each rule fails on bad code (ADR 0003).
- `services/api` is a Spring Boot 3.5 app with two Lambda entry points (HTTP API v2 and WebSocket). It has no routes yet, so every path returns a 404 problem response. Scanner, ai and notifier have plain Lambda handlers that fail closed or return `not_implemented`.
- Built the CDK app in `infra/` with five stacks for dev: `cicd`, `ops`, `data`, `scan`, `app`. 33 CDK assertion tests cover the security-critical properties. `cdk synth` and `cdk diff` both run clean; the diff shows all five stacks as new. **Nothing is deployed and the account is not bootstrapped.**
- **Scanner role ARN is stage-specific:** `arn:aws:iam::<dev-account-id>:role/burncheck-dev-scanner`. The prompt 8 trust policy (and `Link.scannerRoleArn` from the API) must name this dev ARN. Prod gets its own role and ARN later, so dev links will not carry over to prod (DECISIONS #32).
- Scanner concurrency is capped at 2 by `maxConcurrency` on the SQS event source, with no reserved concurrency anywhere (DECISIONS #33).
- `.github/workflows/deploy-dev.yml` is manual only and uses GitHub OIDC. There are no AWS secrets in GitHub.
- Changed SPEC "CI/CD": deploys are started by hand, not on merge to main (DECISIONS #34).

- Node is pinned to 24.22.3 (LTS) in `.nvmrc` and `.node-version`, and CI reads `.nvmrc`. CDK's jsii runtime is tested with Node 22 and 24, not 26, and warns on 26. Run `fnm use` (or `nvm use`) in the repo before `cdk` or `./gradlew build`. The two files must hold the same version.

### First dev deploy (2026-11-14)

Deployed from `main` at `23feb24` plus the stack split on `chore/first-dev-deploy`, one stack at a time, each after a reviewed `cdk diff`. Every `cdk` command ran on Node 24.22.3 (`fnm exec --using=24.22.3`).

| Stack | Status | Notes |
|---|---|---|
| `CDKToolkit` | `CREATE_COMPLETE` | `cdk bootstrap` with the default `AdministratorAccess` execution policy (DECISIONS #39), termination protection on, bootstrap version 33 |
| `burncheck-dev-ops` | `CREATE_COMPLETE` | Budget `burncheck-dev-monthly`: $50, credits excluded, alerts at 50/80/100%. Alerts topic `burncheck-dev-alerts` |
| `burncheck-dev-data` | `CREATE_COMPLETE` | 3 DynamoDB tables, on-demand, TTL enabled. Termination protection on |
| `burncheck-dev-dsql` | **not deployed, removed** | DSQL replaced by DynamoDB on 2026-11-22 (ADR 0004) |
| `burncheck-dev-scan` | `CREATE_COMPLETE` | Queue, DLQ, alarm (`OK`), scanner Lambda, soft kill switch `off`, hard-deny policy attached to nothing |
| `burncheck-dev-app` | `CREATE_COMPLETE` | API, WebSocket, AI and notifier Lambdas; HTTP and WebSocket APIs |
| `burncheck-dev-cicd` | `CREATE_COMPLETE` | GitHub OIDC provider and `burncheck-dev-github-deploy` (exact `aud` and `sub` for `main`, no managed policies) |

**What the first deploy proved**
- `AWS::Budgets::Budget` deploys in ap-south-1 even though the type registry reports it as `NON_PROVISIONABLE`.
- SnapStart works on arm64 for Java 21 in ap-south-1. All four app functions and the scanner have `OptimizationStatus: On` on their `live` alias.
- API cold start, measured from the API Lambda's logs: the snapshot init runs at publish time (5.1 to 5.6 s, off the request path), and the first request restores in **0.50 s** and is handled in 0.32 s. Warm requests take 3 to 5 ms, and memory use is 186 MB of 1024 MB. End to end from a laptop in India: 1.10 s cold, 0.14 to 0.18 s warm.
- `GET /v1/<anything>` returns 404 with `application/problem+json`. Paths outside `/v1` get API Gateway's own 404 and never reach Lambda. WebSocket `$connect` returns 401.
- The dev APIs are public but expose nothing. This is a known exception to rule 10 until prompts 11 and 12 (SECURITY.md, "Other tracked items"). **Do not point any web build at them.**

**Fixes made during the deploy**
- **Aurora DSQL is blocked in this account.** The first `burncheck-dev-data` deploy failed with "Aurora DSQL can't create the cluster. Contact AWS Support for more details". It was not a quota or a permissions error. The stack rolled back cleanly (no cluster and no tables were left) and was deleted after turning termination protection off. The cluster moved to its own stack, `burncheck-dev-dsql`, so the tables could deploy (DECISIONS #40). The owner has opened, or will open, an AWS Support case. Deploy `burncheck-dev-dsql` only after Support enables DSQL.
- **`cdk deploy --require-approval broadening` needs an interactive terminal** to ask for confirmation. Claude Code's shell has none, so it aborts before creating anything. Each stack was deployed with `--require-approval never` only after the owner approved its diff, and with `--exclusively` so dependency stacks were not touched.
- **The deploy workflow no longer uses `--all`**, which would try to create the blocked DSQL stack. `deploy-dev.yml` now deploys an explicit stack list. (Since 2026-11-22 there is no DSQL stack; the list stays explicit.)

**First workflow deploy failed on the OIDC subject (2026-11-22).** Run 45016529994 could not assume `burncheck-dev-github-deploy`: GitHub sends the immutable subject (numeric owner and repo ids) and the role expected the name form. Fixed in `CicdStack` (DECISIONS #45) and deployed from a laptop with `cdk deploy burncheck-dev-cicd --exclusively`, since the role cannot update its own trust.

**Still to do (owner)**
1. ~~Set the GitHub variable `AWS_DEPLOY_ROLE_ARN`.~~ Done; Deploy dev works from `main` since 2026-11-22 (run 45018652374).
2. Subscribe to alerts: `aws sns subscribe --profile burncheck-dev --region ap-south-1 --topic-arn arn:aws:sns:ap-south-1:<dev-account-id>:burncheck-dev-alerts --protocol email --notification-endpoint <your email>`, then confirm the email.
3. Create the two SecureString secrets before prompts 12 and 13 (values never in the repo or shell history; `file://` reads a local file you delete afterwards):
   ```bash
   aws ssm put-parameter --profile burncheck-dev --region ap-south-1 --type SecureString \
     --name /burncheck/dev/groq/api-key --value file://groq-key.txt
   aws ssm put-parameter --profile burncheck-dev --region ap-south-1 --type SecureString \
     --name /burncheck/dev/firebase/service-account --value file://firebase-service-account.json
   ```
4. DSQL is no longer needed (ADR 0004). The AWS Support case can be closed. The eight user data tables were deployed on 2026-11-22 (below).

### Kill switches

- **Soft:** `aws ssm put-parameter --name /burncheck/dev/kill-switch/scanner --value on --overwrite`. Set it back to `off` to resume. The scanner honours it from prompt 9a: it reads the parameter right before each AssumeRole, and a scan that finds it on ends `BLOCKED`.
- **Hard:** attach the managed policy `burncheck-dev-scanner-hard-deny` to the role `burncheck-dev-scanner` by hand. CDK creates the policy and never attaches it. The full runbook is prompt 16.

## Prompt 8: Student role template

- The template, generated policy JSON and web allowlist test already existed (pulled forward in prompt 6). The template's permissions, trust policy and parameters did not change in this prompt; only its header comment did, so its SHA-256 changed and `readonly-policy.json` was regenerated.
- The allowlist test moved to Gradle: `ReadOnlyRoleTemplateTest` in `services/common` (8 tests). Checked by breaking the template six ways (an added write action, a wildcard, a removed action, a dropped ExternalId condition, trusting the whole account, a second resource); each was caught. The web test keeps the two web-copy checks, so the web suite is 156 tests.
- IAM Access Analyzer: zero findings on the permissions policy and on the trust policy. Steps are in `templates/README.md`.
- Moved to prompt 11: the auto-connect callback and S3 hosting of the template (DECISIONS #41).
- **Deployed the dev test link (2026-11-14)** into `burncheck-test-student` only, through a reviewed change set: stack `BurnCheckReadOnly` (`CREATE_COMPLETE`), role `BurnCheckReadOnly-dev-test-student`. Nothing was created in `burncheck-dev`. Checked on the deployed role:
  - the trust policy has one statement, naming only `burncheck-dev-scanner` with `StringEquals` on the ExternalId
  - one inline policy with the same 36 actions as the template, no wildcards, no managed policies
  - Access Analyzer on the deployed policies: zero findings on both
  - a dev administrator with the correct ExternalId gets `AccessDenied` on `sts:AssumeRole`, so the role does not trust the dev account as a whole
- Not tested yet: a successful AssumeRole. Only the scanner Lambda's role can do it, and the scanner is a stub until prompt 9. That is prompt 9's first real check.
- The ExternalId is in `.local/test-student-link.env` (git-ignored, owner's machine only). Prompt 9 needs a decision on where the scanner reads it from on dev before any database exists. **Decided in prompt 9a:** on the link's `links` item, seeded by `scripts/dev/seed-test-link.sh` (DECISIONS #46).

## 2026-11-22: DynamoDB tables and the first CI deploy

- **First successful workflow deploy:** Deploy dev run 45018652374, from `main` at `c716591`, through GitHub OIDC with no stored AWS keys. This proves the deploy role and its immutable-subject trust (DECISIONS #45, SECURITY loophole 6). The run before it (45016529994) was refused at `configure-aws-credentials` because of the old subject. The trust fix was deployed from a laptop first (`cdk deploy burncheck-dev-cicd --exclusively`, `UPDATE_COMPLETE` 11:41 UTC), because the role cannot update its own trust.
- **Checked read-only afterwards.** All 11 tables are `ACTIVE` and on-demand:

  | Table | Deletion protection | PITR | Encryption | TTL | Indexes |
  |---|---|---|---|---|---|
  | users | on | on | KMS | none (by design) | 1 GSI |
  | links | on | on | KMS | none (by design) | 2 GSIs |
  | scans | on | on | KMS | `expiresAt` | 1 LSI |
  | findings | on | on | KMS | `expiresAt` | 2 LSIs |
  | history, records, reference, connections | on | on | KMS | `expiresAt` | records: 1 GSI |
  | idempotency, quotas, ai-cache | off | off | AWS-owned | `expiration` / `expiresAt` | none (unchanged short-lived tables) |

  `burncheck-dev-dsql` does not exist, and `aws dsql list-clusters` is empty.
- **What the run changed in each stack:**
  - `data`: created the eight tables, plus the stack description and CDK metadata.
  - `cicd`: no change in this run (it was already updated).
  - `ops`: not touched.
  - `app` and `scan`: **every Lambda got a new code package and a new published version, and the `live` aliases moved.** No IAM, API, queue, alarm or configuration resource changed.
- **Why the Lambdas were redeployed with no code change:** the deployed zips and a local build differ only in `lib/common.jar`. Every file inside it has the same CRC; only the jar's entry timestamps differ (CI 2026-11-22 11:43:22, local 2026-11-13/14). The outer `lambdaZip` is reproducible (`isPreserveFileTimestamps = false`), but the plain `jar` task of the modules it bundles is not. So every clean build, which is every CI run, makes new asset hashes, and every deploy publishes new versions and takes new SnapStart snapshots. This is harmless but noisy, and it hides real code changes in `cdk diff`. **Fixed (PR #7):** every archive task in `burncheck.java-conventions` now sets `isPreserveFileTimestamps = false` and `isReproducibleFileOrder = true`. CI runs `scripts/check-reproducible-lambdas.sh`, which builds the four Lambda zips twice from clean and fails if any hash differs (it failed on main before the fix). Deploy dev #3 (run 45210594004) published new versions of all five functions one last time; Deploy dev #4 (run 45211923524, same commit `1b292d1`) reported no changes on all five stacks and uploaded no Lambda code.

## Prompt 9a: scan engine core

What is in it, and what is not, is in DECISIONS #46 to #50.

### Proving the scanner on the test-student account (after the PR merges)

1. Before you run Deploy dev, look at `cdk diff burncheck-dev-data burncheck-dev-scan`. Expected:
   - scan stack: new code, version and alias, two DynamoDB statements, four new environment variables, and the queue visibility timeout going from 660 to 3600
   - data stack: no change
   - **no replacement of the `burncheck-dev-scanner` role**
2. Run **Deploy dev** from `main`.
3. Positive path. Each script prints only the id it creates.
   ```bash
   LINK=$(scripts/dev/seed-test-link.sh)
   SCAN=$(scripts/dev/enqueue-test-scan.sh "$LINK")
   scripts/dev/show-test-scan.sh "$SCAN"      # expect COMPLETED or PARTIAL
   ```
4. Negative control (required):
   ```bash
   BAD=$(scripts/dev/seed-test-link.sh --wrong-external-id)
   SCAN_BAD=$(scripts/dev/enqueue-test-scan.sh "$BAD")
   scripts/dev/show-test-scan.sh "$SCAN_BAD"  # expect FAILED, failureReason ACCESS_DENIED
   ```
5. CloudTrail evidence. CloudTrail takes about 5 to 15 minutes to show events. Run this once with `--profile burncheck-test-student` and once with `--profile burncheck-dev`:
   ```bash
   aws cloudtrail lookup-events --profile burncheck-test-student --region ap-south-1 \
     --lookup-attributes AttributeKey=EventName,AttributeValue=AssumeRole --max-results 50 \
     --query 'Events[].CloudTrailEvent' --output text \
     | jq -r '[.eventTime, (.requestParameters.roleSessionName // "-"), (.errorCode // "OK")] | @tsv'
   ```
   - test-student: expect one `burncheck-dev-test-student OK` only.
   - dev: expect that same `OK`, plus one `-  AccessDenied` at the negative control's time. A denied cross-account `AssumeRole` is logged only in the caller's account, and with no request parameters (see the 2026-11-23 proof below).
6. Logs: `aws logs tail /aws/lambda/burncheck-dev-scanner --profile burncheck-dev --region ap-south-1 --since 30m`. Lines carry only the scan id, the status and counts, with no ARN, account id or ExternalId.

### Proven on dev (2026-11-23)

Deploy dev run 45237029258 ran from `main` at `02b30eb` (the PR #10 merge), 18:18 to 18:28 UTC, and succeeded. Read-only checks afterwards:
- `burncheck-dev-scan` is `UPDATE_COMPLETE`.
- The scanner's `live` alias points at version 4: Active, 600 s timeout.
- The environment is `STAGE`, `KILL_SWITCH_PARAMETER`, `LINKS_TABLE`, `SCANS_TABLE`, `LEASE_SECONDS` and `SCAN_BUDGET_SECONDS`.
- The queue visibility timeout is 3600 s.
- The role has the two new statements: `ReadLinkForScan` (`dynamodb:GetItem`) and `LeaseAndFinishScan` (`dynamodb:UpdateItem`).

Both scans were queued at 18:33:09 UTC with the runbook scripts. The fixed test uid is `dev-test-student`.

| | Positive | Negative control |
|---|---|---|
| Link | `19b75aec-…` (real ExternalId) | `a44cc08e-…` (`--wrong-external-id`, a random 48-character value) |
| Scan | `ac82622e-3c02-4d7f-b542-833d3ec4562a` | `eb89163f-4eaf-4c3f-82af-7958e89c8632` |
| Final status | `COMPLETED` | `FAILED`, `failureReason` `ACCESS_DENIED` |
| Findings | 2: CRITICAL 1, HIGH 1 | 0 |
| Coverage gaps | 0 (17 enabled regions plus the 2 global collectors) | 0 |
| Started → finished (scan item) | 18:33:09.912 → 18:33:21.735 (11.8 s) | 18:33:11.190 → 18:33:12.848 (1.7 s) |
| Lambda duration / billed | 12 229 ms / 12 407 ms | 2 019 ms / 2 161 ms |
| SnapStart restore | 480 ms | 468 ms |
| Max memory | 277 MB of 1024 MB | 193 MB |
| `checkRegistryVersion` | 1 | 1 |

- **Which findings.** The scan stores counts only; findings are persisted from prompt 12. Each severity belongs to exactly one of the three checks, so the two findings are:
  - CRITICAL is `root-mfa`, the only CRITICAL check. `GetAccountSummary` reports `AccountMFAEnabled: 0` on the test-student account. That account is an Organizations member, so root may have no password at all, which this check cannot see (DECISIONS #51).
  - HIGH is `cloudtrail-off`, the only HIGH check. No trail is logging in the test-student account.
  - No MEDIUM finding, so no running EC2 instances.
- **CloudTrail, `AssumeRole` events:**

  | Time (UTC) | Account | Session | Duration | Result | Caller |
  |---|---|---|---|---|---|
  | 18:33:11 | test-student (role owner) and dev (caller) | `burncheck-dev-test-student` | 900 s | OK | `burncheck-dev-scanner` |
  | 18:33:12 | dev (caller) only | not recorded | not recorded | `AccessDenied` | `burncheck-dev-scanner` |

  - **The denied call** (checked 2026-11-29 in CloudTrail event history, ap-south-1 and us-east-1 in both accounts). It is in the dev account only, in ap-south-1. The `errorMessage` says the scanner role is not authorized to perform `sts:AssumeRole` on `BurnCheckReadOnly-dev-test-student`. That is the trust policy's ExternalId condition rejecting the wrong value.
    - `requestParameters`, `responseElements` and `sharedEventID` are all null, so CloudTrail does not record the session name or the duration for a denied call.
    - The event is recorded in BurnCheck's own account (the caller), which is where denied attempts are monitored. The role owner's account records the successful 18:33:11 call.
- **Log check.** I read every line of `/aws/lambda/burncheck-dev-scanner` from the deploy to the end of both scans (22 lines). Our lines carry only the scan id, the status and counts:
  - `scan eb89163f…: FAILED (ACCESS_DENIED): findings=0 bySeverity={} gaps=0`
  - `scan ac82622e…: COMPLETED: findings=2 bySeverity={CRITICAL=1, HIGH=1} gaps=0`

  Grepping the log found no test-student account id (0), no ExternalId (0, checked against `.local` without printing it), and no ARN apart from the Lambda runtime version ARN on the platform's `INIT_START`/`RESTORE_START` lines.
- **The SLF4J notice.** At init the log shows `SLF4J: Failed to load class "org.slf4j.impl.StaticLoggerBinder" … Defaulting to no-operation (NOP) logger implementation`, twice, once per concurrent init.
  - The AWS SDK and Apache `httpclient5` log through `slf4j-api` 1.7.36, and the package has no SLF4J binding. SLF4J therefore drops their log output, which is harmless: our own lines go to stdout.
  - It also showed that SDK 2.59's default HTTP client, `apache5-client` (with `httpclient5` and `httpcore5`), was bundled. The exclusions removed only the older `apache-client` and Netty. Every client is set to url-connection explicitly, so Apache 5 is unused weight.
  - Fixed on 2026-11-29 (DECISIONS #52). `apache5-client` is now excluded for every Lambda in `burncheck.lambda-conventions`, and the scanner ships `slf4j-nop` 1.7.36.
    - `verifyLambdaZip`, part of `check`, fails the build if any zip has an Apache HTTP client, HttpComponents or Netty jar.
    - The scanner zip went from 48 081 453 to 45 959 288 bytes (−2.1 MB, 48 → 45 jars). The api, ai and notifier zips did not change.
    - Run against the zip's own jars, SLF4J binds to nop and prints no notice. Not yet seen on a deployed Lambda: that needs a deploy.

## Prompt 9b: the remaining checks

- 25 active checks plus 1 planned (DECISIONS #53 to #59). Six global and fourteen regional collectors were added, all inside the 36-action template, with no infra or permission change.
- Every finished scan carries its coverage notes (DECISIONS #57). The contract has `Report.notChecked`; the mock report has the three Free plan notes. The UI shows gaps and notes in prompt 12.
- The scanner zip is 91.0 MB (102.4 MB unzipped), up from 46.0 MB (51.5 MB), because of 14 more SDK service modules. `verifyLambdaZip` fails above 200 MB unzipped (Lambda's limit is 250 MB). Deploys upload through the CDK asset bucket, so the 50 MB direct-upload limit does not apply.
- Tests: 115 scanner tests and 43 common tests, including one test per collector and check, plus fix-placeholder checks on every finding.

### Re-proving on dev (after the 9b merge and a Deploy dev run)

Follow the 9a runbook above (steps 1 to 6). Expected on the test-student account:
- `checkRegistryVersion` 2.
- `root-mfa` HIGH, not CRITICAL (no root keys), and `cloudtrail-off` HIGH.
- `budget-missing` and `billing-alarm-missing` unless a budget or us-east-1 billing alarm exists.
- `credits-runway` only if the account is on the Free plan and ends within 14 days.
- 3 coverage notes on a Free plan account, 4 otherwise.
- The log line ends `gaps=<n> notes=<n>`. No ARN, account id or ExternalId in the logs.

Record the results here in the next code PR.

### Proven on dev (2026-11-29, 9b)

**Deploy dev run 46301779732** ran from `main` at `0ef62b0` (PR #13 plus the split workflow from #14), 19:35:45 to 19:43:51 UTC, and succeeded.
- Step times: CDK CLI 2 s, runner and heap 42 s, Gradle build 61 s, synth 7 s, diff 90 s, deploy 255 s.
- The runner had 4 CPUs and about 16 GB. The Gradle daemon heap was 2 GiB, and 7.6 GB was free after the build.
- Diff: 3 stacks unchanged, `scan` and `app` changed. Deploy: about 10 s each for cicd, ops and data, about 80 s each for app and scan.
- The scanner's `live` alias points at version 5: 91,059,895 bytes, identical to the local reproducible 9b zip. SnapStart is On.

Both scans were queued at 20:10:29 UTC with the runbook scripts.

| | Positive | Negative control |
|---|---|---|
| Scan | `94dc9fd7-5930-4634-a8e2-1d31600887f9` | `d890f066-84b2-460f-a0f6-3f70b015c631` |
| Final status | `COMPLETED` | `FAILED`, `ACCESS_DENIED` |
| Findings | 4: HIGH 2, MEDIUM 2 | 0 |
| Coverage gaps | 0 | 0 |
| Coverage notes | 4 (the 3 fixed ones and `promo-credits-not-checked`) | none |
| `checkRegistryVersion` | 2 | 2 |
| Started → finished (scan item) | 20:10:33.1 → 20:11:19.7 (46.6 s) | 20:10:34.1 → 20:10:35.6 (1.5 s) |
| Lambda duration / billed | 47 215 ms / 47 389 ms | 1 800 ms / 1 960 ms |
| SnapStart restore | 704 ms | 561 ms |
| Max memory | 465 MB of 1024 MB | 206 MB |

**Compared with 9a (2026-11-23)** on the same account, which has no running resources:

| | 9a | 9b |
|---|---|---|
| Scan duration | 12.2 s | 47.2 s (3.9×) |
| Restore | 480 ms | 704 ms |
| Max memory | 277 MB | 465 MB |
| Snapshot init at publish | 0.8 to 1.0 s | 2.8 to 3.1 s |

- **Why the scan takes longer.** Regional collectors went from 1 to 15 across 17 regions, and global collectors from 2 to 8: about 263 reads. `AwsAccountReader` runs at most 8 at once (`MAX_PARALLEL`). At roughly 1.4 s per read, that is about 33 rounds, close to the 47 s measured.
  - **Correction (2026-12-02, prompt 10a):** this line used to say each read opens a new client. It does not. `SessionClients` builds one client per service and region on first use and sends every call through one HTTP client per scan, and `SessionClientsTest` now pins that. Each service and region is a different endpoint, though, so most of the ~263 reads still do their own TLS handshake. Where the time actually goes is now logged per scan (the `timings:` line, DECISIONS #62).
  - This is well within the 600 s timeout and the scan budget.
  - If scans of accounts with real resources get slow, the lever is `MAX_PARALLEL`, not memory. Memory peaked at 465 of 1024 MB. That is a later change, not done here.
- **Which findings.** The scan stores counts only until prompt 12, so I read the same data with a read-only session in the test-student account:
  - `root-mfa` HIGH: MFA 0 and root keys 0, so HIGH, not CRITICAL (DECISIONS #51).
  - `cloudtrail-off` HIGH: 0 trails.
  - `budget-missing` MEDIUM: 0 budgets.
  - `billing-alarm-missing` MEDIUM: 0 `EstimatedCharges` alarms in us-east-1.
  - The account has 0 IAM users and no running resources, so no other check can fire. The counts match exactly.
- **Why the promo-credits note.** `GetAccountPlanState` returns `ResourceNotFoundException` ("Missing data for account") for this Organizations member account. The collector records plan NONE, so `credits-runway` does not run and the note is attached (DECISIONS #56).
- **CloudTrail, `AssumeRole` by the scanner:**
  - test-student: one event, 20:10:34, `burncheck-dev-test-student`, 900 s, OK.
  - dev: that same OK, plus 20:10:35 `AccessDenied` with no request parameters. That matches the 9a finding that a denied cross-account call is logged only in the caller's account.
- **Log check.** All 40 lines from the last hour: 0 account ids (either account), 0 twelve-digit numbers, 0 ARNs outside the platform's `INIT_START`/`RESTORE_START` lines, and 0 matches for the ExternalId (checked against `.local` without printing it).
  - Our lines: `scan 94dc9fd7…: COMPLETED: findings=4 bySeverity={HIGH=2, MEDIUM=2} gaps=0 notes=4` and `scan d890f066…: FAILED (ACCESS_DENIED): findings=0 bySeverity={} gaps=0 notes=0`.
  - **No SLF4J notice**, which confirms the PR #12 fix on a deployed Lambda.
- `show-test-scan.sh` did not print `coverageNotes`; it does now.

### Deploy dev run 46280683265 (e2a100c, 2026-11-29): cancelled at the 30-minute job limit

- **Where it stopped.** The build and tests passed in 2m21s. Then `cdk diff` printed nothing for 27.5 minutes until the job was cancelled, and Deploy was skipped. Java and Node processes were still running at cleanup, so the CDK app (synth) hung before any AWS call. In the last good run (Nov 23), synth took about 18 s.
- **Nothing changed on dev.** All five stacks are `*_COMPLETE` (last updated Nov 22 to 23) with no change sets. The scanner's `live` alias still points at version 4, the 9a code, with SnapStart On and init 0.8 to 1.0 s.
- **Not reproduced.** The same commit synthesizes all stacks locally in 2 to 5 s, and the workflow and `infra/` had not changed since the good run.
- **What changed so the next run shows where it stops** (DECISIONS #61):
  - Runner CPU, memory and disk, plus the Gradle daemon's real heap, are printed first. CI pins the daemon heap at 2 GiB: the runner has 2 CPUs and about 8 GB.
  - Each step has its own timeout, and synth runs verbose, without `-q` on the Gradle call.
  - The regular CI job runs the same CLI synth on every code PR.

## Prompt 10a: pricing and runway

- **Price List probe (2026-12-02).** Attribute names and values were read from the live Price List (`aws pricing get-products`, ap-south-1 endpoint, our dev account; public data). 80 products were saved, trimmed, as test fixtures in `services/scanner/src/test/resources/pricing/`.
  - Usage types carry an irregular region prefix: `APS3-` in Mumbai, `EU-` in Ireland, none in N. Virginia. `TS-` (trust store) and `Outposts-` look like prefixes but are not, and `PriceCatalogTest` pins all four cases.
  - One EC2 page is 100 products, about 900 KB, in 0.56 s. The job streams page by page and reads 4 regions at a time.
- **Tests.** Scanner 180 (was 115 at 9b), common 61, store 12, infra 69. Web: 164 unit tests and 21 Playwright flows. Screens checked in dark and light at 1280 and 1440 (Home, finding detail, History).
- **Scanner zip.** 91,394,829 bytes, up 0.3 MB for the `pricing` SDK module (the pricing job runs from the same package).

### Re-measuring on dev (after the 10a merge and a Deploy dev run)

1. Check the deploy: `burncheck-dev-pricing` exists, with its `live` alias, the `burncheck-dev-pricing-weekly` schedule (Mon 02:00 UTC) and the `burncheck-dev-pricing-job-failed` alarm. The scanner has `REFERENCE_TABLE` and `dynamodb:Query` on `burncheck-dev-reference`.
2. Fill the price table once by hand. Then confirm there are items for every region and that the largest item is far under 400 KB:
   ```bash
   aws lambda invoke --profile burncheck-dev --region ap-south-1 \
     --function-name burncheck-dev-pricing:live --cli-read-timeout 900 /dev/stdout
   aws logs tail /aws/lambda/burncheck-dev-pricing --profile burncheck-dev --region ap-south-1 --since 20m
   ```
   Expect one `pricing: regions=… written=… notOffered=… failed=[]` line, and the run time from the REPORT line.
3. Run the 9a runbook scan (steps 1 to 4) **twice**: one on a cold instance, then one within 10 minutes on the warm one. For each, record the `timings:` line, the Lambda duration and `burnCents=… runwayDays=…`. Compare with 9b's 47.2 s.
4. Negative control and the log grep as in 9a (steps 4 to 6). The new lines carry phase names, milliseconds and service names only.

### Measured on dev (2026-12-02, 10a)

Deploy dev run 46923133472 ran from `main` at `d80d6a7` (PR #15) and succeeded.
- The `scan` and `app` stacks are `UPDATE_COMPLETE`; the other three are unchanged.
- The scanner's `live` alias points at version 6, and `burncheck-dev-pricing` at version 1. Both are 91,394,829 bytes, identical to the local reproducible zip, with SnapStart on.
- The weekly schedule targets `burncheck-dev-pricing:live`.

**Pricing job, invoked by hand at 16:20 UTC:**
- 3 min 41 s, 260 MB of 1024, restore 409 ms.
- 36 regions: 330 items written and 20 services not offered.
- **10 reads failed with Price List `ThrottlingException`**, despite adaptive retry with its default 3 attempts. Among them: `us-east-1|rds`, `ap-northeast-1|ec2`, `ap-northeast-1|rds`, `eu-west-1|vpc`, `us-east-2|ebs`.
  - The job wrote the rest, then failed the invocation as designed, and `pricing-job-failed` went to ALARM. That proves the alerting path.
  - Fixed in 10b (DECISIONS #70).
- The largest item is RDS in us-west-2: about 100 KB and 2,016 keys, a quarter of DynamoDB's 400 KB limit.

**Scans of the test-student account** (no running resources):

| | 9b | 10a cold | 10a warm |
|---|---|---|---|
| Lambda duration | 47.2 s | 41.2 s | 18.5 s |
| Region list | – | 6.5 s | 0.7 s |
| Account read | – | 37.6 s | 18.3 s |
| Price table read | – | 0.7 s | 0 s (cached) |
| EC2 summed call time | – | 78.9 s | 52.2 s |
| Max memory | 465 MB | 489 MB | 489 MB |

- Both scans completed with 4 findings (2 HIGH, 2 MEDIUM), no gaps, 4 notes, registry version 3, burn $0 exact, and no runway date (paid plan).
- **Cold vs warm.** The warm scan still builds new clients and a new HTTP client, so the halving is not connection reuse. A SnapStart-restored JVM runs the SDK's code paths cold the first time. SnapStart priming addresses this in 10b (DECISIONS #71).
- **Negative control (wrong ExternalId):** `FAILED`, `ACCESS_DENIED`, 137 ms in total.
- **Log check.** All 36 scanner and pricing lines from the hour: 0 account ids (either account), 0 twelve-digit numbers, 0 ARNs outside the platform's INIT/RESTORE lines, and 0 ExternalId matches.

## Prompt 10b: FX, pricing throttling, priming and the public-repo cleanup

- **Public-repo scan (2026-12-02).** History is kept as it is (DECISIONS #73). Full history (117 commits, every added line and every message) and the current files:
  - **No secrets anywhere:** no keys, tokens, private keys, service-account JSON or ExternalId. Nothing from `.local/` or `learn/` was ever committed.
  - **History only:** one real account id (the dev account, inside an ARN in a web mock, added and removed on 2026-11-13), the owner's personal email as the author address of every commit, and 4 Co-Authored-By trailers. See "Carried to prompt 16".
  - **Current files:** none of these. Mock data no longer uses a real person's name or site. Commits from now on use the GitHub noreply address.
  - gitleaks now runs in CI over the full history (DECISIONS #72).
- **Tests:** scanner 187, api 26, infra 71; web unchanged except the mock names.
- **Priming cost:** 0.8 s in a cold test JVM. The init phase was 2.8 to 3.3 s before.

### Re-measuring on dev (after the 10b merge and a Deploy dev run)

1. Check the deploy: `burncheck-dev-fx` and its `fx-daily` schedule (16:30 UTC) and `fx-job-failed` alarm exist. Note the scanner's new init duration (priming runs inside it).
2. Rerun the pricing job (as in 10a, step 2). Expect `failed=[]`, a `retried=` count, and items for `us-east-1|rds`, `ap-northeast-1|ec2` and `ap-northeast-1|rds`.
3. Invoke the FX job once and read the item:
   ```bash
   aws lambda invoke --profile burncheck-dev --region ap-south-1 --function-name burncheck-dev-fx:live /dev/stdout
   aws dynamodb get-item --profile burncheck-dev --region ap-south-1 --table-name burncheck-dev-reference \
     --key '{"pk":{"S":"FX"},"sk":{"S":"USD-INR"}}' --consistent-read
   ```
   Expect `{"outcome":"FRESH"}`, and `lastAttemptOk` true with today's (or the last ECB) date.
4. Scan twice (cold, then warm within 10 minutes). Compare with 41.2 s cold and 18.5 s warm. The goal is a cold scan close to the warm one.
5. Run the negative control and the log grep as before.

### Measured on dev (2026-12-02, 10b)

Deploy dev run 46932561456 (#9) ran from `main` at `3d6154e` (PR #16), 17:15 to 17:22 UTC, and succeeded.
- The `app` and `scan` stacks are `UPDATE_COMPLETE`; the other three are unchanged.
- The scanner's `live` alias points at version 7 and `burncheck-dev-pricing` at version 2. Both are 91,401,562 bytes, with SnapStart on. `burncheck-dev-fx` is at version 1 (28,722,987 bytes, 512 MB).
- Schedules: `burncheck-dev-pricing-weekly` and `burncheck-dev-fx-daily`. Alarms `pricing-job-failed`, `fx-job-failed` and `scan-dlq-not-empty` are all OK.

**Init time with priming (DECISIONS #71).** The scanner's snapshot init went from 2.8 to 3.3 s (version 6) to **8.3 to 8.8 s** (version 7), about 5.5 s more. That is far above the 0.8 s measured in a cold test JVM.
- The init runs once per published version, when the snapshot is taken, and no scan pays it. The scanner's cold restore went to 794 ms (it was 468 to 480 ms in 9a).
- Without SnapStart, Lambda allows an init of at most 10 s, and 8.8 s is close to that. Priming must stay behind SnapStart.

**Pricing job**, invoked by hand at 17:25 UTC (version 2):
- 3 min 23 s, 260 MB of 1024, restore 413 ms.
- `regions=36 written=340 notOffered=20 retried=0 failed=[]`. The 10 pairs that were throttled in 10a, among them `us-east-1|rds`, `ap-northeast-1|ec2` and `ap-northeast-1|rds`, now have items. The reference table holds 340 price items plus the FX item.
- `retried=0`: with 2 regions in parallel and 10 attempts, nothing was throttled at all, so the retry pass has not yet run on dev. Only `RefreshPricesTest` covers it.
- `pricing-job-failed` went back to OK at 17:29 UTC.

**FX job**, invoked by hand at 17:25 UTC: `fx: FRESH`, 3.2 s, 178 MB of 512, restore 674 ms. The item holds rate `92.99` for 2026-12-02 and `lastAttemptOk` true.

**Scans of the test-student account** (no running resources). The cold scan was the first invocation of version 7; the warm one was queued 8 s after it finished.

| | 10a cold | 10b cold | 10a warm | 10b warm |
|---|---|---|---|---|
| Lambda duration | 41.2 s | **23.2 s** | 18.5 s | 18.3 s |
| Restore | – | 794 ms | – | – |
| Lease | – | 1,182 ms | – | 36 ms |
| Link read | – | 52 ms | – | 13 ms |
| Kill switch (SSM) | – | 450 ms | – | 23 ms |
| AssumeRole | – | 155 ms | – | 30 ms |
| Region list | 6.5 s | 0.7 s | 0.7 s | 0.6 s |
| Account read | 37.6 s | 19.8 s | 18.3 s | 18.2 s |
| Price table read | 0.7 s | 0.8 s | 0 s (cached) | 0 s (cached) |
| Checks | – | 60 ms | – | 0 ms |
| Finish | – | 37 ms | – | 45 ms |
| EC2 summed call time | 78.9 s | 60.2 s | 52.2 s | 52.0 s |
| Max memory | 489 MB | 490 MB | 489 MB | 497 MB |

- Scans `8e40b642-…` (cold) and `e4ceff0c-…` (warm), link `8afff079-…`: both `COMPLETED`, with 4 findings (2 HIGH, 2 MEDIUM), no gaps, 4 notes, registry version 3, burn $0 exact, and no runway date (paid plan). Same as 10a.
- **Cold vs warm: 4.9 s apart, down from 22.7 s.** The goal (a cold scan close to the warm one) is met for the student-session paths: the account read is 19.8 s cold against 18.2 s warm.
  - About 2.6 s of what is left is the first own-account calls (lease, kill switch, price read, AssumeRole). Priming leaves these out on purpose (#71): their first calls must be real and happen after restore.
  - The warm scan is still bounded by EC2's 17 regions, with its slowest calls at 52 s summed. Next come SageMaker (17.3 s) and ELB (11.6 s).
- **Negative control (wrong ExternalId):** scan `37b42c69-…` on link `f3186e31-…` is `FAILED`, `ACCESS_DENIED`. The Lambda took 141 ms and the scan 138 ms (lease 36, link 11, kill switch 24, AssumeRole 33, finish 31).
- **Log check.** All 70 lines of the scanner, pricing and FX logs from the deploy to the end of the scans: 0 account ids (either account), 0 twelve-digit numbers, 0 ARNs outside the platform's INIT/RESTORE lines, and 0 ExternalId matches.

**CI on the PR #16 merge.**
- The GitHub outage meant CI never ran on the PR #16 branch, and CI #50 (`d80d6a7`) was cancelled.
- CI #52 on `3d6154e` passed gitleaks, web and e2e, but the Gradle build failed. `PriceCatalogTest.ec2LinuxOnDemandByInstanceType` hit a `NullPointerException`: the `ap-south-1|ec2` entry was missing.
- **Cause.** Since #70, `RefreshPrices` writes from 2 virtual threads at once, but the test's capture store put into a plain `HashMap`, so a write could be lost. The bug is in the test only: the real store writes to DynamoDB, and `RefreshPricesTest` already used a `ConcurrentHashMap`.
- **Fix.** The capture map is now a `ConcurrentHashMap`. The failure never reproduced locally, before or after the fix (15 repeated runs after it, all passing).

## Carried to prompts 12 and 14 (wide cost ranges)

- **Say which finding makes the burn range wide, then let the user narrow it.** Some ranges are wide because the read-only role cannot see a size (DECISIONS #65).
  - Example: a SageMaker endpoint is $43.80 to $591.74 a month per instance (ml.t2.medium to ml.g4dn.xlarge in ap-south-1). An OpenSearch domain is $38.69 to $236.52.
  - One such finding can decide the high-end burn, and the runway projects from that high end (#66). A student then sees a short runway without knowing why.
- **Prompt 12 (the worker writes results).** When one finding's range width (max − min) is more than half of the total burn's range width, store its finding id on the scan summary, and send it as `Report.burnRangeDrivenBy` (contract change first). Compute it in `ScanEvaluation` from integer cents, next to the burn.
- **Prompt 14 (real API in the web app).**
  - Under the burn tile and the runway caption, show: "Most of this range is one SageMaker endpoint whose size we can't see", linking to that finding.
  - On the finding, offer "Set the real instance type". The user picks from the price keys we have for that service and region (a select list, not free text). The estimate becomes exact and is labelled "size you entered".
- **Rules for the user-entered size.**
  - It is the user's claim, not AWS data. It is stored per finding (the finding id is stable across scans, ADR 0004) and checked against the price table keys with Zod and Bean Validation.
  - It is ownership-checked like any finding write (404 if not owned), and it never changes severity or Fixed status (only re-check does).
  - It is dropped if a later scan shows the resource changed. If the role ever gains a permission that reveals the size (for example `sagemaker:DescribeEndpointConfig`), the scan's own value wins. Adding that permission needs the owner's approval (CLAUDE.md rule 1).

## Carried to prompt 15 (security pass)

- **Clean up the CDK assets bucket with `cdk gc`, not a lifecycle expiry.** Every deploy uploads new Lambda zips (the scanner zip alone is 91 MB) to `cdk-hnb659fds-assets-<account>-ap-south-1`, and nothing removes old ones. On 2026-12-02 it held 42 objects, 249 MB: about $0.01 a month, but it only grows.
  - A blind S3 lifecycle rule ("expire after N days") also deletes the assets that deployed stacks still point at. A CloudFormation rollback, or a redeploy of an unchanged stack, then fails because its zip is gone.
  - `cdk gc` deletes only assets that no deployed stack template references. It tags unreferenced assets as isolated first, and deletes them only after a buffer. Our dev bootstrap is version 33, and `cdk gc` needs 21 or later.
  - Its `--rollback-buffer-days` defaults to **0**, which would delete the previous version's assets at once and break a rollback. Always pass a buffer:
    ```bash
    cd infra
    cdk gc aws://<account>/ap-south-1 --unstable=gc --type all \
      --rollback-buffer-days 30 --created-buffer-days 7 --action print   # dry run first
    cdk gc aws://<account>/ap-south-1 --unstable=gc --type all \
      --rollback-buffer-days 30 --created-buffer-days 7                  # then for real
    ```
  - The deploy role cannot do this (it can only assume the bootstrap roles), so run it by hand with an admin profile. Or decide in prompt 15 whether a scheduled job is worth a dedicated role.
  - Check on CLI 2.1148: whether `--unstable=gc` is still required, and that `--action print` lists only assets no stack in `cdk list` uses.

## Carried to prompt 16 (production)

- **Closed 2026-12-02: public history is kept as it is (DECISIONS #73).** What it holds, for the record: The repo is public, so all of this is already visible to anyone who cloned or browsed it.
  - **The dev account id**, in one ARN in `apps/web/lib/mocks/handlers-connect.ts`: added in `8b27c68`, removed in `e6bcf9b`, both on 2026-11-13. `.gitleaksignore` lists the two findings by fingerprint so CI passes. An account id is not a credential, but it helps target phishing and enumeration.
  - **The owner's personal email** as the author address of all 117 commits before 10b. From 10b on, commits use the GitHub noreply address (repo-local git config).
  - **4 Co-Authored-By trailers** (`7a03ebc`, `8f416a8`, `1b03784`, `53816e9`). Attribution has been off since 2026-11-13 (`.claude/settings.json`).
  - **What a rewrite would have taken** (not done):
    - `git filter-repo` with `--mailmap` (old email to the noreply address), `--replace-text` (the account id to `<dev-account-id>`) and `--message-callback` (drop the trailers). Then `.gitleaksignore` goes away.
    - Every hash from 2026-11-13 on changes, so old links to commits and PR diffs break.
    - A one-off force push to `main` with branch protection relaxed; open branches rebuilt on the new history.
    - GitHub keeps the old commits reachable through `refs/pull/*` and caches. Removing them needs a GitHub Support request.
    - Forks and existing clones keep the old history, and nothing can remove it from those.
  - **Kept:** costs nothing further. The CI scan stops any new exposure.
- **Landing page check count.** `apps/web/app/page.tsx` says "26 checks … and strange-region activity". 25 run today; the 26th (never-used regions) ships in prompt 12 (DECISIONS #55). Before the landing page goes public in prompt 16, the copy must match the active check count.
