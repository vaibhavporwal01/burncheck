# Building BurnCheck with Claude Code (IntelliJ)

Web first. Run the prompts in order, one per Claude Code session, and merge each before starting the next.

## A. One-time setup

1. **Accounts and keys** (have these before prompt 7):
   - A dedicated AWS account for BurnCheck (not your personal one), with a $50 budget alarm and MFA on root.
   - A Firebase project with Google sign-in and App Check enabled.
   - A Groq API key (free tier).
   - A domain name.
   - A working GitHub account for the repo and CI.
   - Check that Aurora DSQL and Bedrock Nova Lite are available in your chosen region. Prompt 7 asks Claude Code to confirm this.
2. **Install Claude Code:** `curl -fsSL https://claude.ai/install.sh | bash` (or `brew install --cask claude-code`). Run `claude` once and sign in.
3. **IntelliJ plugin:** Settings > Plugins > Marketplace > install "Claude Code [Beta]" > restart. Then open the IntelliJ terminal and run `claude` (or run `/ide` from an external terminal). Cmd+Esc (Ctrl+Esc on Windows/Linux) opens it quickly.
4. **Create the repo folder** `burncheck/` and open it in IntelliJ. Copy in:
   - `CLAUDE.md` and `.mcp.json` at the root
   - `docs/DESIGN.md` and `docs/PROMPTS.md`
   - `docs/SPEC.md`: open the BurnCheck v1 Spec doc, use Export > Markdown, and save it under this name
5. **Figma:** in Claude Code run `/mcp`, pick `figma`, then Authenticate. Test with: "Get a screenshot of node 12:786 in file vJkr7k8KLa85nThBIiQJ1R".
   - Your Figma seat may allow only a few MCP calls per month. If calls start failing, follow DESIGN.md section 8 (export PNGs) and tell Claude Code to use `docs/design/web/*.png` instead.
6. Run `git init`, make the first commit, and push to a private GitHub repo.

## B. Working rules for every prompt

- Press Shift+Tab until you are in plan mode, paste the prompt, read the plan, then approve it.
- When it finishes, check the output yourself: open the page in both themes, or run the tests.
- Run `/clear` between prompts so each one starts with a clean context. CLAUDE.md reloads automatically.
- If something looks off from the Figma, say exactly what: "the sidebar is 260px, the design says 248px".
- Commit after each prompt. If it goes wrong, use `git restore .` and retry with a tighter prompt.

## C. Prompts

### Phase 1: Web UI on mock data

**0. Monorepo**
```
Read CLAUDE.md, docs/SPEC.md and docs/DESIGN.md. Set up the monorepo layout from CLAUDE.md:
pnpm workspace with apps/web (Next.js App Router, TypeScript strict, Tailwind, ESLint, Prettier,
Vitest, Playwright), empty Gradle multi-module skeleton for services/* and infra (Java 21,
Spotless, no code yet), .editorconfig, .gitignore, and a root README with run commands.
Add a GitHub Actions workflow that runs web lint + typecheck + test and ./gradlew build on PRs.
No features yet. Show me the plan first.
```

**1. API contract**
```
From docs/SPEC.md, write api/openapi.yaml (OpenAPI 3.1) covering: auth/session, account links
(create, verify, delete), scans (trigger with Idempotency-Key, status, list), findings (list,
detail, mark fixed, snooze), inventory, plan/runway, teardown checklist, act-now, history,
settings, feedback, admin, and AI (cost preview, explain, chat with streaming, including the
Quick Ask context object {page, findingId?, resourceId?}). Use RFC 9457 problem+json for errors,
UUID ids, cursor pagination. Then set up openapi-typescript in apps/web with a `gen:api` script
and generate the types. List anything in the spec that was ambiguous instead of guessing.
```

**2. Tokens, theme, base components**
```
Implement the design system from docs/DESIGN.md in apps/web: CSS variables for dark and light
(section 2), Tailwind theme mapping, shadcn/ui init wired to those variables, next-themes
(class attribute, default dark), Geist and Geist Mono via the geist package, and the type scale
as Tailwind utilities. Build the components in section 5: Logo, Button (all 7 variants),
SeverityBadge (5), sidebar NavItem, plus StatCard, DataTable, EmptyState, Toast, Dialog.
Use the Figma MCP for the Components page (node 3:2) once to check sizes and padding.
Add a /dev/components page that shows every component in both themes. No raw hex in components.
Also: copy brand/ into apps/web/public (favicon.ico, favicon.svg, apple-touch-icon, icon-192/512,
a web manifest) and build a Logo component from brand/mark.svg + the ~/burncheck wordmark
(DESIGN.md 1a). Add lib/money.ts with formatMoney(cents, currency, rate) following DESIGN.md 1b
(USD default, INR estimate with Indian digit grouping), a CurrencyToggle component (Figma 27:36)
backed by a small currency store persisted per user, and unit tests for formatMoney edge cases
(0, $0.48, $8.45, $148, $12,460 -> ₹ grouping).
```

**3. App shell, Quick Ask, Landing**
```
Build the signed-in app shell: 248px sidebar, 56px top bar with › breadcrumbs, region selector,
theme toggle and account menu, content padding 28/32. Then build Quick Ask exactly as in
docs/DESIGN.md section 6: fixed launcher on every /app route except /app/ask, Ctrl/Cmd+J
shortcut, 420px slide-over panel with context chip, page-aware suggestions, streaming message
list, "Open full chat" link, focus trap and Esc to close. Use a mock streaming response for now.
Then build the Landing page at /. Figma: Home 12:786 (shell), Quick Ask 21:1366 dark and
21:1852 light, Landing 14:671 dark and 18:2254 light. Add Playwright tests for the shortcut
and for the theme toggle.
```

**4. Core screens on mocks**
```
Set up MSW with handlers and realistic fixtures generated from api/openapi.yaml types (one
student account, 14 findings across all severities, ~40 resources in 3 regions, credits and
runway data). Set up TanStack Query with the typed client. Build Home (/app), Finding detail
(/app/findings/[id]) including the fix-steps list with copyable CLI and console steps, and
Inventory (/app/inventory) with filters and sorting. Include loading, empty and error states.
Figma dark/light: Home 12:786 / 18:628, Finding 12:1035 / 18:965, Inventory 12:1409 / 18:1149.
Fetch one frame at a time. Compare your result against the Figma screenshot before finishing.
```

**5. Remaining app screens**
```
Using the same mocks and patterns, build: Plan (13:524 / 18:1459) with the runway chart in
Recharts, Ask full chat (13:757 / 18:1712) sharing conversation state with Quick Ask, Teardown
(13:1045 / 18:1886), Act now (13:1268 / 18:2100), History (14:1285 / 18:2781), Settings
(14:1538 / 18:2995) and Admin (14:1820 / 18:3184, behind an admin flag). Do them one screen at
a time and stop after each for me to review.
```

**6. Onboarding and auth**
```
Add Firebase Auth (Google sign-in) and App Check to apps/web, with route protection for /app
and /admin. Build Connect AWS (14:808 / 18:2476): shows the per-link ExternalId, the one-click
CloudFormation launch link, the read-only permission list, and a verify step. Build First scan
(14:1017 / 18:2597) with live progress (mock the WebSocket for now). Env vars go in
.env.local.example, never committed. Add security headers and a strict CSP in next.config.
Then build the beginner Setup guide drawer from DESIGN.md section 7: "New to AWS?" card, 560px
drawer with CloudFormation and Manual IAM tabs (Figma 29:1777 / 29:2291 and 29:2012 / 29:2500),
before-you-start checks, 6 steps with console-path chips, troubleshooting, revoke. "Copy policy
JSON" copies the exact policy from templates/burncheck-readonly.yaml (generate a JSON file at
build time so they can never drift). Keep the step text in one content file so Android can reuse it.
```

At this point the whole web app is clickable in both themes. Deploy it to Amplify as a preview if you want something to show early.

### Phase 2: Backend

**7. Backend skeleton and infra**
```
Read SPEC sections Architecture and Security baseline. First confirm from current AWS docs
which regions support Aurora DSQL and Bedrock Nova Lite, and recommend one. Then create the
Gradle modules services/common, api, scanner, ai, notifier and the CDK app in infra (Java):
DSQL cluster, DynamoDB tables (idempotency, quotas, ai-cache) with TTL, SQS queue + DLQ, API
Gateway HTTP + WebSocket, Lambda functions with SnapStart, the scanner role limited to
sts:AssumeRole on arn:aws:iam::*:role/BurnCheckReadOnly-*, SSM parameters for secrets, a
kill-switch parameter, budget alarms. Add GitHub OIDC deploy role and a deploy workflow for a
dev stage. Only cdk synth and cdk diff, do not deploy.
```

**8. Student role template**
```
Write templates/burncheck-readonly.yaml: a CloudFormation template that creates role
BurnCheckReadOnly-<suffix> trusting only our scanner role with the ExternalId parameter, with
the exact read-only actions from SPEC Security baseline and nothing else. No wildcards on
actions beyond Describe/List/Get of the named services. Add a test that parses the template
and fails if any action is not on the allowlist, and document how to run IAM Access Analyzer
policy validation on it.
```

**9. Scan engine**
```
In services/scanner build the scan engine: assume the student role (ExternalId, 15-minute
session), fan out across enabled regions with virtual threads, per-service collectors using AWS
SDK v2 with retries and throttling backoff, then a Check interface with one class per check
from SPEC "v1 features" (cost burners and security). Each finding has severity, estimated
monthly cost, evidence, and fix steps (console steps + CLI). Unit-test every check with
fixture responses. A partial failure in one region or service must not fail the scan; record
it as a coverage gap.
```

**10. Pricing and runway**
```
Add the pricing job: fetch the prices we need from the AWS Price List API on a schedule, store
a compact table, and use it to estimate monthly cost per resource. Implement the credits
runway calculation from SPEC. Show estimates as ranges where usage is unknown. Unit tests with
fixed price fixtures. All money is integer USD cents. Add a daily FX job that fetches the USD->INR
reference rate from Frankfurter (ECB data), caches it in DynamoDB with its date, falls back to
the last good rate if the fetch fails, and exposes it as GET /fx/usd-inr.
```

**11. REST API**
```
Implement services/api against api/openapi.yaml: Spring Security resource server validating
Firebase ID tokens and App Check, ownership checks on every resource (404 when not owned),
Bean Validation, RFC 9457 errors, Bucket4j rate limits, idempotency filter backed by DynamoDB,
JPA entities and Flyway migrations for Aurora DSQL (UUID keys, no sequences, OCC retry on
40001), springdoc. Add a contract test that fails if the controllers drift from openapi.yaml,
and ArchUnit rules for module boundaries. Integration tests for auth and ownership.
```

**12. Pipeline, schedules, notifications**
```
Wire the scan pipeline: POST /scans enqueues to SQS, the worker runs the engine and writes
results, progress is pushed over the WebSocket API, failures go to the DLQ with an alarm.
Add EventBridge Scheduler for scheduled scans and the Act now rules, and services/notifier
for SES email and FCM push with user preferences and unsubscribe. Respect the kill switch.
```

**13. AI service**
```
Build services/ai with Spring AI: Groq primary, Bedrock Nova Lite fallback behind a
Resilience4j circuit breaker. Features from SPEC "AI features": tutorial cost preview, Ask
chat with streaming, project grouping, Explain simply. Tools are an allowlist of read-only
queries over the user's own stored scan data, each scoped by uid. Quick Ask context ids are
ownership-checked before any tool uses them. AWS resource names and tags are passed as quoted
data. Add per-user daily quotas, the DynamoDB response cache, output validation, and an eval
set of at least 30 cases including prompt-injection attempts in resource tags.
```

### Phase 3: Connect, harden, ship

**14. Real API in the web app**
```
Switch apps/web from MSW to the real dev API behind an env flag (keep MSW for tests). Wire
auth tokens and App Check headers, the WebSocket for scan progress, and chat streaming for
both Quick Ask and /app/ask. Add Playwright end-to-end flows: sign in, connect, first scan,
open a finding, mark fixed, ask a question from Quick Ask.
```

**15. Security pass**
```
Go through SPEC "Security review" loophole by loophole (all 20). For each: show where it is
handled in code, add a test that proves it, or implement the fix if missing. Then run the
"Pre-launch checklist" and report pass/fail per item. Add dependency scanning, secret
scanning and CodeQL to CI. Do not mark anything as done without a test or a config reference.
```

**16. Production**
```
Prepare the prod stage: custom domain, CloudFront + WAF rules, Amplify hosting, alarms and a
dashboard, log retention, backups, runbook in docs/RUNBOOK.md (deploy, rollback, kill switch,
incident steps), privacy policy and terms pages. Show me cdk diff for prod and wait for my go.
```

**17. Android (later, in Android Studio)**
```
Read docs/DESIGN.md sections 6 and 7 (Android table) and api/openapi.yaml. Create apps/android
with Kotlin, Compose, Hilt, Retrofit, Room, FCM and Glance, a Compose theme from the same
tokens (dark and light), and build the screens in the order of the Android table. Start with
the plan only.
```
