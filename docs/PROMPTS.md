# Building BurnCheck with Claude Code (IntelliJ)

Web first. Run the prompts in order, one per Claude Code session, and merge each before starting the next.

## A. One-time setup

1. **Accounts and keys** (have these before prompt 7):
   - A dedicated AWS account for BurnCheck (not your personal one), with a $50 budget alarm and MFA on root.
   - A Firebase project with Google sign-in and App Check enabled.
   - A Groq API key (free tier).
   - A domain name.
   - A working GitHub account for the repo and CI.
   - Check that Bedrock Nova Lite is available in your chosen region. Prompt 7 asks Claude Code to confirm this.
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
(create, verify, delete), scans (trigger with an Idempotency-Key header (UUID per click), status,
list), findings (list, detail, POST /findings/{id}/recheck, POST /findings/{id}/snooze with a
reason; there is no "mark fixed"), report a wrong finding, inventory (with project grouping),
credits runway (GET /credits/runway), teardown checklist, act-now, history, settings, admin, and
AI (tutorial cost preview, explain, chat returning the full answer with no streaming, including
the Quick Ask context object {page, findingId?, resourceId?}). No events endpoints (v2).
Use RFC 9457 problem+json for errors,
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
(DESIGN.md 1a). Add lib/money.ts with formatMoney(cents, currency, rate?) following DESIGN.md 1b
(rate required only for INR; /mo amounts and tiles whole dollars at or above $10, cents below;
balances always in cents; INR whole rupees with Indian grouping, labelled an estimate), a
CurrencyToggle component (Figma 27:36) backed by a small currency store persisted per user, and
unit tests for at least the DESIGN.md 1b cases: (14833,'USD') -> $148; (845,'USD') -> $8.45;
(14218,'USD', balance) -> $142.18; (14833,'INR',84) -> ₹12,460; (148333,'INR',84) -> ₹1,24,600;
plus 0 and $0.48.
```

**3. App shell, Quick Ask, Landing**
```
Build the signed-in app shell from docs/DESIGN.md section 4: 248px sidebar (logo, account
switcher, nav, credits runway card, account menu with the theme toggle at the bottom), 56px top
bar (› breadcrumb, scan status, currency toggle, region selector, search, Scan now, bell),
content padding 28/32. Then build Quick Ask exactly as in docs/DESIGN.md section 6: fixed
launcher on every /app route except /app/ask, Ctrl/Cmd+J shortcut, 420px slide-over panel with
context chip, page-aware suggestions, message list with a "thinking" state (no streaming),
"Open full chat" link, focus trap and Esc to close. Mock the chat with a full answer after an
800 ms delay.
Then build the Landing page at /. Figma: Home 12:786 (shell), Quick Ask 21:1366 dark and
21:1852 light, Landing 14:671 dark and 18:2254 light. Add Playwright tests for the shortcut
and for the theme toggle.
```

**4. Core screens on mocks**
```
Set up MSW with handlers and realistic fixtures generated from api/openapi.yaml types (one
student account, 14 findings across all severities, ~40 resources in 3 regions, credits and
runway data). Set up TanStack Query with the typed client. Build Home (/app), Finding detail
(/app/findings/[id]) including the fix-steps list with copyable CLI and console steps,
"I fixed it, re-check" (the only path to Fixed), "Mark as expected" with a reason, and the
"Report a wrong finding" button and dialog, and Inventory (/app/inventory) with filters and
sorting. Include loading, empty and error states.
Figma dark/light: Home 12:786 / 18:628, Finding 12:1035 / 18:965, Inventory 12:1409 / 18:1149.
Fetch one frame at a time. Compare your result against the Figma screenshot before finishing.
```

**5. Remaining app screens**
```
Using the same mocks and patterns, build: Plan (13:524 / 18:1459), the AI tutorial cost preview
only (paste a tutorial, Estimate cost, Save as plan; no runway here), Ask full chat (13:757 /
18:1712) sharing conversation state with Quick Ask, Teardown (13:1045 / 18:1886), Act now
(13:1268 / 18:2100), History (14:1285 / 18:2781) with the credits runway chart in Recharts,
Settings (14:1538 / 18:2995, including display currency and theme) and Admin (14:1820 /
18:3184, behind an admin flag). Also add the "Group by project" toggle to Inventory on mock
groups. Do them one screen at a time and stop after each for me to review.
```

**6. Onboarding and auth**
```
Add Firebase Auth (Google sign-in) and App Check to apps/web, with route protection for /app
and /admin. Build Connect AWS (14:808 / 18:2476): shows the per-link ExternalId, the one-click
CloudFormation launch link, the read-only permission list (the action count is read from the
template at build time, never hardcoded), and a verify step. Build First scan
(14:1017 / 18:2597) with live progress (mock the WebSocket for now). Env vars go in
.env.local.example, never committed. Add security headers and a strict CSP in next.config.
Then build the beginner Setup guide drawer from DESIGN.md section 7: "New to AWS?" card, 560px
drawer with CloudFormation and Manual IAM tabs (Figma 29:1777 / 29:2291 and 29:2012 / 29:2500),
before-you-start checks, 6 steps with console-path chips, troubleshooting, revoke. "Copy policy
JSON" copies the exact policy from templates/burncheck-readonly.yaml (generate a JSON file at
build time so they can never drift). Keep the step text in one content file so Android can reuse it.
```

At this point the whole web app is clickable in both themes. If you want something to show early, deploy it as a password-protected Amplify branch with mock data only and no backend. No public deploy until SPEC security items 1 to 7 are closed.

### Phase 2: Backend

**7. Backend skeleton and infra**
```
Read SPEC sections Architecture and Security baseline. First confirm from current AWS docs
which regions support Bedrock Nova Lite, and recommend one. Then create the
Gradle modules services/common, api, scanner, ai, notifier and the CDK app in infra (Java):
DynamoDB tables (idempotency, quotas, ai-cache) with TTL (user data tables: ADR 0004), SQS queue + DLQ, API
Gateway HTTP + WebSocket, Lambda functions with SnapStart, the scanner role limited to
sts:AssumeRole on arn:aws:iam::*:role/BurnCheckReadOnly-*, SSM Parameter Store SecureString
for secrets (no Secrets Manager), the kill switch at both levels (a soft SSM parameter, and a
hard deny-all policy created detached and never attached by CDK), budget alarms. Add GitHub OIDC deploy role and a deploy workflow for a
dev stage. Give each service domain/, application/, adapters/ and entry/ packages, and add
ArchUnit layer rules (CLAUDE.md "Architecture and folder structure"): domain must not depend
on application, adapters or Spring; application must not depend on adapters; services must
not import each other's adapters. Only cdk synth and cdk diff, do not deploy.
```

**8. Student role template**
```
Write templates/burncheck-readonly.yaml: a CloudFormation template that creates role
BurnCheckReadOnly-<suffix> trusting only our scanner role with the ExternalId parameter, with
the exact read-only actions from SPEC Security baseline (36) and nothing else. No wildcards on
actions. Add a test that parses the template and fails if the action set differs from the
allowlist in either direction, emit the policy JSON and action count at build time for the web
app (Connect AWS and the setup guide read them; nothing hardcodes the count), and document how
to run IAM Access Analyzer policy validation on it.
```

**9. Scan engine**
```
In services/scanner build the scan engine: check the soft kill switch (SSM parameter), then
assume the student role (ExternalId, 15-minute session), fan out across enabled regions with virtual threads, per-service collectors using AWS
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
Bean Validation, RFC 9457 errors, Bucket4j rate limits, idempotency filter backed by DynamoDB
(client Idempotency-Key, plus a per-link 5-minute dedupe on scan triggers), DynamoDB
repositories in services/store on the Enhanced Client behind application ports (keys and
access patterns in ADR 0004; conditional writes with version attributes), account and link
deletion that empties every Tables.ownedByUser() table, least-privilege grants per Lambda, springdoc.
Add a contract test that fails if the controllers drift from openapi.yaml, and the ArchUnit
STS rule (only services/scanner may call STS; the layer rules exist since prompt 7).
Integration tests for auth, ownership and deletion on Testcontainers DynamoDB Local, with
tables created from Tables.ALL.
```

**12. Pipeline, schedules, notifications**
```
Wire the scan pipeline: POST /scans enqueues to SQS, the worker runs the engine and writes
results, progress is pushed over the WebSocket API, failures go to the DLQ with an alarm.
Add EventBridge Scheduler for scheduled scans and the Act now rules, and services/notifier
for SES email and FCM push with user preferences and unsubscribe. Respect the soft kill switch.
```

**13. AI service**
```
Build services/ai with Spring AI: Groq primary, Bedrock Nova Lite fallback behind a
Resilience4j circuit breaker. Features from SPEC "AI features": tutorial cost preview, Ask
chat (full answer over HTTP, no streaming), project grouping (backend for the Inventory
"Group by project" toggle), Explain simply. Tools are an allowlist of read-only
queries over the user's own stored scan data, each scoped by uid. Quick Ask context ids are
ownership-checked before any tool uses them. AWS resource names and tags are passed as quoted
data. Add per-user daily quotas, the DynamoDB response cache, output validation, and an eval
set of at least 30 cases including prompt-injection attempts in resource tags.
Then add Grounded answers (SPEC "Grounded answers (RAG)"): a weekly EventBridge ingestion job
over the allowlisted corpus (AWS docs and pricing pages for the 26 checked services, plus our
fix guides) that cleans, chunks (~500 tokens, 50 overlap), embeds with Bedrock Titan Text
Embeddings v2 and stores in S3 Vectors, plus a BM25 index in S3. Expose a `search_knowledge`
tool: hybrid retrieval (vector + BM25, reciprocal rank fusion) to top 20, rerank to top 5,
cite every claim, refuse below the confidence threshold. One answer can combine it with the
account tools. Add eval set 3 (50 golden questions: recall@5, citation accuracy, faithfulness)
to CI for services/ai.
```

### Phase 3: Connect, harden, ship

**14. Real API in the web app**
```
Switch apps/web from MSW to the real dev API behind an env flag (keep MSW for tests). Wire
auth tokens and App Check headers, the WebSocket for scan progress, and chat requests for
both Quick Ask and /app/ask. Add Playwright end-to-end flows: sign in, connect, first scan,
open a finding, "I fixed it, re-check", ask a question from Quick Ask.
```

**15. Security pass**
```
Go through SPEC "Security review" loophole by loophole (all 20; item 9 is deferred to v2 with
Events). For each: show where it is handled in code, add a test that proves it, or implement
the fix if missing, and update its row in docs/SECURITY.md. Then run the
"Pre-launch checklist" and report pass/fail per item. Add dependency scanning, secret
scanning and CodeQL to CI. Do not mark anything as done without a test or a config reference.
```

**16. Production**
```
Prepare the prod stage: custom domain, CloudFront + WAF rules, Amplify hosting, alarms and a
dashboard, log retention, backups, runbook in docs/RUNBOOK.md (deploy, rollback, soft kill
switch, attaching the hard deny-all policy, incident steps), privacy policy and terms pages. Show me cdk diff for prod and wait for my go.
```

**17. Android (later, in Android Studio)**
```
Read docs/DESIGN.md sections 6 and 7 (Android table) and api/openapi.yaml. Create apps/android
with Kotlin, Compose, Hilt, Retrofit, Room, FCM and Glance, a Compose theme from the same
tokens (dark and light), a 5-tab bottom nav (Home, Inventory, Plan, Ask, More) with the Quick
Ask FAB on Home, Inventory, Plan and More, and build the screens in the order of the Android
table. Start with the plan only.
```
