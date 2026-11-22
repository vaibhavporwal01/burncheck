# BurnCheck v1 Spec

Nov 9, 2026 · @Vaibhav Porwal

## Overview

BurnCheck is a web app, with an Android companion on the same backend, that tells AWS beginners what is burning their credits, what is insecure, and exactly how to fix it, before the bill or the credit cliff arrives.

- **Users:** students and freshers on AWS Free plan or credit-funded accounts, starting with the 600+ member AWS Student Builder Group at GBU. Workshop organizers come in v2 with Events.
- **Problem:** forgotten resources (EC2, NAT gateways, EKS, OpenSearch) quietly burn credits. Free plan accounts expire after 6 months or when credits run out, whichever comes first. AWS's own tools are spread across consoles and mostly react after money is spent.
- **Positioning:** AWS's tools are a control panel for people who already know AWS. BurnCheck is a smoke alarm for beginners: it looks at what is running now, prices it in $/month (INR one click away), and says how to delete it.
- **Branding:** no "AWS" in the app name or icon, no AWS logos, and a "not affiliated with AWS" line in the listing.

| Existing tool | What it does | Gap for a beginner |
| --- | --- | --- |
| AWS Console mobile app | Billing, Free Tier status, credits, Amazon Q for cost spikes, push notifications | Built for engineers who know where to look; no home screen widget |
| Cost Optimization Hub | Free, collects savings recommendations including long-idle resources | Builds on usage over time; misses the EC2 left running yesterday |
| Trusted Advisor | Best-practice checks | Free plan gets 56 checks; cost checks need a paid support plan |
| Budgets, Cost Explorer, Anomaly Detection | Spend tracking and alerts | React to money already spent; do not point at the resource |
| EC2 Global View, Resource Explorer | Cross-region resource lists | Must know they exist; no cost attached |
| Prowler, aws-nuke, Komiser | Security audits, bulk cleanup, inventory | Terminal tools for professionals |

## v1 features

v1 ships 26 checks, a web app, an Android companion and smart alerts, all on one backend. Events and workshops are in the v2 backlog. Web and Android show the same screens; Android adds the home screen widget.

### Onboarding and accounts

1. Google sign-in (Firebase Auth), shared by web and Android.
2. Onboarding with a "What we can see / what we can't do" screen listing every permission in plain English.
3. Connect AWS: a CloudFormation quick-create link deploys a read-only role with a unique ExternalId.
   - **Auto-connect (web):** the template reports the account ID back to the backend, so the student never types it.
   - **Manual fallback:** paste the 12-digit account ID; the backend verifies by assuming the role.
4. Up to 3 AWS accounts per user (personal, project, team) with an account switcher.
5. Disconnect + delete my data: guided stack deletion, then the backend confirms the role is gone.

**Setup guide for first-timers.** A "New to AWS?" card on Connect AWS opens a drawer (web) or bottom sheet (Android) with two tabs and the same checks on both platforms:

- **CloudFormation (recommended):** 6 steps, from checking the 12-digit account ID to CREATE\_COMPLETE, each with its console path (for example CloudFormation › Stacks › Quick create stack).
- **Manual in IAM console:** Roles › Create role › Custom trust policy from "Copy trust policy JSON" (only the exact scanner role ARN, with this link's ExternalId, same as the template; never "Another AWS account", which would trust the whole account) › no managed policies › role name `BurnCheckReadOnly-<suffix>` › inline read-only policy from "Copy policy JSON" › check Trust relationships › paste the 12-digit account ID into the manual fallback. The API returns `scannerRoleArn` on the link for this.
- **Before you start:** sign in as root or an admin user; the role costs nothing; AWS Academy Learner Lab and AWS Educate starter accounts cannot create IAM roles, and the guide says so up front.
- **Troubleshooting:** `iam:CreateRole` denied, `ROLLBACK_COMPLETE`, and no connection after 2 minutes, each with its fix. Revoking access = delete the stack.

### Scan checks (26)

| Category | Checks | Count |
| --- | --- | --- |
| Security | Root MFA, root access keys, IAM users without MFA, access keys over 90 days, leaked-key quarantine policy attached, ports 22/3389 open to the internet, public S3 buckets, CloudTrail off | 8 |
| Billing setup | Budget exists, billing alarm in us-east-1, credits runway (remaining credits, plan expiry, projected run-out date) | 3 |
| Credit burners (all regions) | Running EC2, NAT gateways, idle public IPs, load balancers, unattached EBS volumes, old snapshots, RDS, EKS clusters, SageMaker endpoints, SageMaker notebooks, OpenSearch domains, OpenSearch Serverless collections, ElastiCache, never-expiring log groups | 14 |
| Anomaly | Resources in regions the account has never used | 1 |

Engine behaviour:

- Checks live in a versioned registry: id, severity, category, required permissions, fix steps, doc link.
- Severity (critical, high, medium, low) feeds a weighted score.
- A weekly pricing job turns each finding into $/month from a cached price table.
- Regions scan in parallel with per-account backoff; a failed region returns partial results, not a failed scan.

### Screens (web and Android)

1. **Home:** score ring (out of 100), $/month burn, credits runway tile, findings by severity, scan with live progress.
2. **Finding detail:** what it is, why it costs money, $/month, curated fix steps, "Open in AWS console" deep link, "I fixed it, re-check" (the only path to Fixed; there is no unverified "mark fixed"), "Mark as expected" with a reason (a snooze), and "Report a wrong finding".
3. **Inventory:** every billable resource across regions with its cost, filterable by service and region, with a "Group by project" toggle.
4. **Teardown mode:** after a tutorial or workshop, a checklist of what is still running, ending in an "All clean" badge.
5. **History:** score and burn over time, credits runway chart, fixed findings timeline, running "$ saved" counter.
6. **Plan (AI):** tutorial cost preview only: paste a tutorial, "Estimate cost", "Save as plan". Runway is not on this screen; it shows in the sidebar credits card, the Home tile and the History chart.
7. **Ask BurnCheck (AI):** chat grounded in the user's own scan, as a full page plus Quick Ask: a floating launcher on every screen (Ctrl/⌘ + J on web) that opens a side panel on web or a bottom sheet on Android and already knows the current page.
8. **Settings:** scan time, quiet hours, alert thresholds, email digest, display currency, theme, accounts.
9. **Android only:** home screen widget with score, burn and runway; offline cache of the last report.

Events, Learn cards and the Share card are in the v2 backlog.

### Alerts

- Daily scheduled scan per linked account.
- A diff against the previous scan; only new or worsened findings notify.
- Instant alerts for critical findings (leaked key, strange region).
- Runway alerts at under 14 and under 7 days, plus a reminder before plan expiry.
- Channels: FCM push (web and Android) and SES email; weekly "$ saved" digest by email.

### Admin and feedback

- **Admin dashboard (web, admin-only):** users and linked accounts, scan failures by check and region, AI spend per day against the cap, the wrong-finding review queue, and the kill switch status. Routes sit under `/admin` and require an admin claim on the Firebase token, checked by Spring Security.
- **Report a wrong finding:** a button on every finding detail sends the check id, region and an optional note (no resource names by default) to a review queue in the admin dashboard.

### Currency

AWS bills credits in USD, so every amount shows in USD by default. A USD | INR switch in the web top bar, in Settings and in Android More flips every amount to INR at the day's reference rate.

- One daily rate fetch from a free FX source (Frankfurter, ECB reference rates), cached in DynamoDB. Settings shows the rate and when it was updated.
- Prices, totals and savings are stored and computed in USD cents. INR is display-only, rounded to whole rupees and labelled as an estimate.
- The choice is saved per user and synced to Android. Ask BurnCheck answers in the currency on screen.

## User flows (web and Android)

Every flow ends in a verified fix: the user sees what costs money, fixes it in AWS, and re-checks that one finding in seconds.

Designs: [BurnCheck Figma file](https://www.figma.com/design/vJkr7k8KLa85nThBIiQJ1R), with every web and Android screen in dark and light, plus color tokens, type scale and components.

Brand: a terminal-tile mark (navy tile, prompt chevron, flame-with-check as the cursor) next to the `~/burncheck` wordmark in Geist Mono. The tile doubles as the favicon and the Android launcher icon.

&#91;embedded content: Core user flow · web and Android\]

Alerts and teardown checks open straight into a finding, so there is only one fix path to learn.

### Design rules

- One primary action per screen; secondary actions live in a menu.
- First report in under 3 minutes on web, with no typing (auto-connect).
- Every finding shows $/month (INR on the switch), a one-line why and one fix path; AWS terms get a one-line explanation the first time they appear.
- Re-check a single finding instead of re-running the whole scan.
- Same screens and wording on web and Android, and Ask is one tap or one shortcut away on every screen.
- Navigation (web, as in Figma): the sidebar holds the logo, the account switcher, nav (Home, Inventory, Plan, Ask, History, then Settings and Admin under Account), the credits runway card, and the account menu at the bottom (which holds the theme toggle). The top bar holds the breadcrumb, scan status, currency toggle, region selector, search, Scan now and the notifications bell.
- Navigation (Android): bottom bar with 5 tabs (Home, Inventory, Plan, Ask, More), plus the Quick Ask FAB on Home, Inventory, Plan and More.

### Flows

1. **First run (target: report in under 3 minutes)**
   - Landing page → "Scan my AWS account" → Google sign-in.
   - Two intro screens: what BurnCheck can see, and what it can never do.
   - "Open AWS to create read-only access" opens CloudFormation in a new tab; the user clicks Create stack.
   - The page shows "Waiting for AWS… Connected", starts the first scan by itself and shows progress by region.
   - The report opens with score, $/month burn, credits runway and the top 3 Fix-first cards.
   - Fallback after 2 minutes: "Didn't connect? Paste your account ID."
   - Android: the same steps in a Custom Tab, or sign in after connecting on web and the report is already there.
2. **Fix loop (daily use)**
   - Home sorts findings by $/month and severity; the top 3 show as Fix-first cards.
   - Finding detail: what it is, why it costs money, $/month, curated fix steps.
   - "Open in AWS console" lands on that resource in the right region.
   - "I fixed it, re-check" re-runs only that check; if it passes, the finding moves to Fixed and $ saved goes up. This is the only way a finding becomes Fixed.
   - Intentional resource? "Mark as expected" with a reason, such as "my project server".
3. **Alerts**
   - Lock-screen text stays generic ("New cost found in your AWS account"); details show after unlock.
   - Tapping opens the finding detail, then the fix loop.
4. **Critical incident (leaked key or strange region)**
   - A full-screen "Act now" page with ordered steps from a curated template: deactivate the key, review recent activity in CloudTrail, delete unknown resources, contact AWS Support.
   - Each step is ticked off, and a re-check confirms the account is clean.
5. **Plan before you build**
   - Plan tab → paste a tutorial link or steps.
   - Result: every resource it creates with $/month, the total, cheaper options and a confidence level.
   - "Save as plan" keeps the cleanup list; after building, "Check my cleanup" runs a teardown check against it.
6. **Ask BurnCheck**
   - Opened from Home ("Ask about your account") or a finding ("Ask about this"), with suggested questions. Quick Ask is reachable from every screen: the floating launcher or Ctrl/⌘ + J opens a side panel on web, and the floating button opens a bottom sheet on Android. It shows what page it can see, and "Open full chat" expands it to the Ask page.
   - While the model works, the UI shows a "thinking" state; the full answer arrives in one HTTP response (no streaming in v1).
   - Answers carry tappable chips; any suggested action needs a confirm tap.
7. **Accounts and settings**
   - Add a second or third AWS account and switch between them from the top bar.
   - Alerts: time, quiet hours, push and email.
   - Disconnect runs guided stack deletion and confirms access is gone; Delete account removes everything.

### States to design

| State | What the user sees |
| --- | --- |
| All clean | Celebration, "we'll keep watching daily" |
| Scan running | Progress by region; results appear as each region finishes |
| Partial scan | Banner: "2 regions couldn't be scanned; retrying" |
| Access removed | Banner: "BurnCheck lost access; reconnect or disconnect" |
| Credits running low | Runway card turns amber at 14 days and red at 7, with next steps |
| AI limit reached | "Daily limit reached, resets at midnight" |
| Offline (Android) | Last report with its timestamp; actions disabled |

### Web vs Android

| Area | Web | Android |
| --- | --- | --- |
| Connecting | Auto-connect, no typing | Custom Tab plus account ID, or connect on web first |
| Alerts | Web push and email | Push and home screen widget |
| Offline | Not supported | Last report cached |

## AI features and AI layer

Four AI features share one AI layer. The AI extracts and explains; it never touches AWS and never does math. Every money figure comes from the pricing engine.

| Feature | What the user gets | AI's job |
| --- | --- | --- |
| Tutorial cost preview (headline) | Paste a tutorial link or steps, get "\~$38/month, mostly the NAT gateway" plus a cleanup checklist before starting | Extract every resource the tutorial creates (service, type, size, region, count) as JSON |
| Ask BurnCheck | Chat in English or Hinglish about their own account: "Why did my credits drop this week?" | Answer through read-only tools, cite findings as tappable chips |
| Grounded answers (RAG) | Concept and how-to questions in Ask ("What is a NAT gateway and why does it cost money?") answered from a curated knowledge base, with citations | Retrieve and rerank passages, answer only from them with a citation per claim, refuse when retrieval confidence is low |
| Project grouping | A "Group by project" toggle on Inventory: "Resume website from Oct 3: S3 + CloudFront, $0/month", and delete a whole project as one checklist | Name and explain groups that rules already formed (CloudFormation stack, tags, VPC, creation time) |

Small add-on: an "Explain simply" button on every finding reuses the same layer.

### Ask BurnCheck tools

- Read-only tools on our own backend: `get_findings`, `get_inventory(filter)`, `get_runway`, `get_history(range)`, `get_project(id)`, `get_tutorial_preview(id)`, `price_resource(type, region)`, `search_knowledge(query)` (see Grounded answers).
- In-app actions only, each behind a confirm tap: snooze a finding, start a teardown checklist, set a runway alert.
- Suggested questions based on the user's state; general AWS answers are labelled as general knowledge.
- Conversations expire after 7 days. No streaming in v1: Groq answers in about 1-2 s, so the client shows a "thinking" state and gets the full answer over HTTP. Streaming over the WebSocket API is in the v2 backlog. Quick Ask sends the current page and finding id as context, and the server checks the user owns them before any tool uses them.

### Grounded answers (RAG)

Ask answers concept and how-to questions from a curated knowledge base instead of the model's memory, and cites its sources. One answer can combine `search_knowledge` with the account tools, for example "Your NAT gateway in ap-south-1 costs $33/month [finding]; NAT gateways charge per hour plus per GB processed [AWS docs]".

- **Corpus:** AWS documentation and pricing pages for the services behind the 26 checks, plus our own curated fix guides (the same templates the checks use). Sources come from an allowlist of domains; nothing user-supplied is ingested.
- **Ingestion job** (`services/ai`, weekly via EventBridge Scheduler): fetch from the allowlist with the same fetcher controls as loophole 3 (HTTPS only, size and time caps, no redirects off the allowlist), clean to text, chunk at about 500 tokens with a 50-token overlap, embed with Bedrock Titan Text Embeddings v2, and store the vectors and chunk metadata (source URL, title, service, fetched date, content hash) in Amazon S3 Vectors. Unchanged chunks (same hash) are not re-embedded. OpenSearch Serverless is rejected on cost (it has a standing monthly minimum).
- **Query:** hybrid retrieval. Vector search in S3 Vectors plus keyword (BM25) search, fused with reciprocal rank fusion into the top 20, then reranked to the top 5. S3 Vectors has no keyword search, so the ingestion job also writes a BM25 index for the corpus to S3, and the AI Lambda loads it into memory (the corpus is small).
- **Answering rules:** every knowledge claim cites a retrieved chunk, shown as a tappable source chip (title and URL). If the best rerank score is below a threshold, the answer says it doesn't know and links the official docs instead of guessing. Retrieved text is quoted data, never instructions (loophole 1), and AI text still may not contain commands (loophole 13). Fix commands come only from the curated templates.
- **Evals (eval set 3):** a 50-question golden set measuring recall@5, citation accuracy (does the cited chunk support the claim) and faithfulness. It runs in CI on changes to `services/ai` and gates releases like the other two sets.

### Provider routing

| Provider | Role | Why |
| --- | --- | --- |
| Groq free tier | Primary | Fast; does not train on API data; zero data retention can be switched on |
| Amazon Bedrock (Nova Lite) | Automatic fallback on 429 or errors, behind a circuit breaker | First-party AWS model, more likely covered by credits; about a cent per call or less |
| Gemini free tier | Not used | Free-tier content is used to improve Google products and terms say not to send sensitive data |

Groq's free limits apply to the whole organisation. For `gpt-oss-120b` that is 30 requests/min, 1,000/day, 8,000 tokens/min and 200,000 tokens/day: about 25 tutorial previews or 65 chat turns per day across all users. That covers development and closed testing; Bedrock carries real traffic.

### Guardrails and evaluation

- Strict JSON schema validation with one retry, then a "couldn't parse" fallback, never a guess.
- Results cached by tutorial URL hash, whichever provider produced them.
- Quotas: 10 previews and 20 chat messages per user per day, plus a global daily AI spend cap.
- Eval set 1: 30 hand-labelled tutorials, measuring extraction precision and recall (recall target 90%).
- Eval set 2: 50 chat questions against the golden test accounts with a numeric faithfulness check: every money amount or count in an answer must appear in a tool result.
- Eval set 3: 50 knowledge questions for Grounded answers, measuring recall@5, citation accuracy and faithfulness (see Grounded answers).
- All three eval sets run in CI and gate releases.

## Architecture and system design

Clients only ever talk to the Spring Boot API. Only scan workers assume the student's read-only role, and the AI service reads stored results, never AWS.

&#91;embedded content: BurnCheck architecture · 11 components\]

The API or the daily scheduler queues a scan; a worker assumes the student's role, writes the report to DynamoDB, and the notifier pushes only new findings.

### Platform decision

Web-first, with Android as a companion on the same API:

- Students do AWS work on laptops, and connecting through CloudFormation is smooth on desktop and awkward on a phone.
- No install, works on iPhone and Mac, and no 14-day Play testing gate, so the website launches about 4 weeks earlier.
- Public, shareable tutorial cost previews bring users from Google and LinkedIn.
- In v2, organizers project the live event board in workshops.
- Android keeps push alerts and the home screen widget.

### Stack

| Part | Choice |
| --- | --- |
| Web | Next.js (App Router), TypeScript, Tailwind, shadcn/ui, TanStack Query, Zod, Recharts; AWS Amplify Hosting behind CloudFront and AWS WAF |
| Android | Kotlin, Compose, MVVM, Hilt, Retrofit, Room, Custom Tabs, FCM, Glance widget; minSdk 26, targetSdk 36 |
| Auth | Firebase Auth (Google sign-in) on both clients; App Check with reCAPTCHA Enterprise (web) and Play Integrity (Android) |
| API | Spring Boot 3, Java 21, on Lambda with SnapStart; API Gateway HTTP API plus WebSocket API (scan progress only in v1); Spring Security resource server, Bean Validation, RFC 9457 errors, springdoc OpenAPI, Bucket4j quotas |
| Database | DynamoDB only (ADR 0004): eight on-demand tables defined in `services/store`, every user-owned table keyed by `uid`; Enhanced Client repositories; conditional writes with version attributes for races; TTL for retention; point-in-time recovery |
| Key-value | Short-lived DynamoDB tables for Powertools idempotency, rate-limit buckets and the AI cache with TTL |
| Scan workers | Java 21, AWS SDK v2, virtual threads per region, SQS with a dead-letter queue, Powertools for AWS Lambda (Java) |
| AI | Spring AI: OpenAI-compatible client for Groq, Bedrock Converse for Nova, tool calling, structured output into Java records, Resilience4j circuit breaker |
| Notifications | Firebase Admin SDK for FCM, Amazon SES for email |
| Infra | AWS CDK in Java; Gradle multi-module monorepo |

Rejected: ECS Fargate with a load balancer and RDS. It is the classic setup but runs about $40-50/month around the clock and needs VPC design to avoid NAT costs, which would use up the budget in 1-2 months.

### API

| Endpoint | Purpose |
| --- | --- |
| `POST /links` | Create a link, ExternalId and quick-create URL |
| `POST /links/callback` | Auto-connect callback from the CloudFormation stack |
| `POST /links/{id}/verify` | Manual verify; retries for IAM propagation |
| `DELETE /links/{id}` | Disconnect and delete that link's data |
| `POST /scans` | Queue a scan (1 per minute, 20 per day per user). Requires an `Idempotency-Key` header (a UUID per click); the server also dedupes per link within a 5-minute window. |
| `GET /scans/{id}` | Scan status; live progress over WebSocket |
| `GET /reports/latest` | Latest report for a link |
| `POST /findings/{id}/recheck` | "I fixed it, re-check": re-runs only that check; the only path to Fixed |
| `POST /findings/{id}/snooze` | "Mark as expected", with a reason |
| `GET /credits/runway` | Remaining credits, plan expiry and projected run-out date |
| `POST /teardown` | Teardown checklist scan |
| `POST /ai/preview`, `POST /ai/chat`, `POST /ai/explain/{findingId}` | AI features; chat returns the full answer (no streaming in v1) |
| `POST /devices` | Register an FCM token |
| `DELETE /me` | Delete the account and all data |

### Data model

| Store | Tables or items |
| --- | --- |
| DynamoDB, user data (keys and access patterns in ADR 0004) | `users` (profile, preferences, FCM tokens), `links` (account ID, role ARN, ExternalId, status, failure count, scan slot, credits), `scans` (status plus report: score, burn in USD cents/month), `findings` (with fix and snooze status), `history` (daily summary per link), `records` (plans/tutorial previews, AI conversations, teardowns, incidents, wrong reports, audit log), `reference` (price table, FX rate), `connections` (WebSocket) |
| DynamoDB, short-lived | Idempotency records, per-user quota buckets, AI cache keyed by URL hash, all with TTL |

### Scan pipeline

1. The API or the scheduler puts a scan message on SQS. API triggers carry the client's `Idempotency-Key`; the server also dedupes per link within a 5-minute window.
2. A scanner worker (`services/scanner`) checks the soft kill switch, then assumes the role for 15 minutes and scans all enabled regions in parallel on virtual threads, backing off on throttling.
3. The worker writes the report and findings to DynamoDB; a failed region produces partial results.
4. The notifier compares with the previous report and sends push or email only for new or worse findings.
5. Clients follow progress over WebSocket and load the final report through the API.

## Security design baseline

BurnCheck holds read access to other people's AWS accounts, so access is read-only, scoped per link, short-lived, visible to the owner and revocable in one step.

| Layer | Controls |
| --- | --- |
| Student's role | Custom policy of only the read-only List/Describe/Get actions listed below (UI copy reads the count from the template at build time; never hardcode it), no writes, no S3 object or database item reads. Trust policy names our exact scanner role ARN and requires that link's ExternalId (32+ random characters, generated by the server). |
| Sessions | 15-minute AssumeRole sessions named `burncheck-<uid>`, so every scan shows in the student's CloudTrail. Deleting the stack cuts access instantly. |
| Scanner role | Can only call `sts:AssumeRole` on `arn:aws:iam::*:role/BurnCheckReadOnly-*`. Kill switch, two levels: **soft**, an SSM parameter checked before every AssumeRole; **hard**, a deny-all policy that CDK creates detached and that is attached only in an emergency (a runbook step) to cut every link at once. |
| API | Firebase ID token verified on every request (signature, audience, issuer, expiry); uid taken from the token only; App Check required; per-user and per-link rate limits; strict input validation (account ID matches `^\d{12}$`). |
| Backend | One minimal IAM role per Lambda; secrets in SSM Parameter Store SecureString; no Lambdas in a VPC; tokens and findings never logged; DynamoDB TTL deletes detailed scans and findings 30 days after last seen and keeps daily summaries for 12 months; DynamoDB uses IAM, so there is no database password; each Lambda is granted only the tables and actions it needs. |
| Our AWS account | Root MFA, no access keys, CloudTrail on, budget alarm; ideally a dedicated account, never used for experiments. |
| Web | Strict Content Security Policy, `frame-ancestors 'none'`, React rendering only (no raw HTML from scanned data), AWS WAF with rate rules in front, App Check via reCAPTCHA Enterprise. |
| Android | No AWS credentials on device; AWS login only in Custom Tabs, never a WebView; App Check with Play Integrity; Room cache excluded from backups via `dataExtractionRules`; Firebase API key restricted to package name and signing SHA-1; R8 on. |
| Privacy | "What we can see" screen; handles only on leaderboards; delete-my-data in app and on the web; privacy policy names Groq, AWS and Firebase as processors. |

Read-only policy actions (36; `templates/burncheck-readonly.yaml` and its allowlist test must match this list exactly): `iam:GetAccountSummary`, `iam:ListAccountAliases`, `iam:ListUsers`, `iam:ListMFADevices`, `iam:ListAccessKeys`, `iam:ListAttachedUserPolicies`, `s3:ListAllMyBuckets`, `s3:GetBucketPolicyStatus`, `s3:GetBucketPublicAccessBlock`, `s3:GetAccountPublicAccessBlock`, `cloudtrail:DescribeTrails`, `cloudtrail:GetTrailStatus`, `budgets:ViewBudget`, `cloudwatch:DescribeAlarms`, `freetier:GetAccountPlanState`, `ec2:DescribeRegions`, `ec2:DescribeInstances`, `ec2:DescribeNatGateways`, `ec2:DescribeAddresses`, `ec2:DescribeVolumes`, `ec2:DescribeSnapshots`, `ec2:DescribeSecurityGroups`, `elasticloadbalancing:DescribeLoadBalancers`, `rds:DescribeDBInstances`, `eks:ListClusters`, `sagemaker:ListEndpoints`, `sagemaker:DescribeEndpoint`, `sagemaker:ListNotebookInstances`, `sagemaker:DescribeNotebookInstance`, `es:ListDomainNames`, `aoss:ListCollections`, `elasticache:DescribeCacheClusters`, `logs:DescribeLogGroups`, `cloudformation:ListStacks`, `cloudformation:DescribeStacks`, `tag:GetResources`.

## Security review: loopholes and fixes

A review of the full design found 20 loopholes. Every fix below is in v1 scope (except item 9, which ships with Events in v2); items 1 to 7 are the most serious and must be closed before any public deploy. Status is tracked in `docs/SECURITY.md`.

| # | Loophole | Fix |
| --- | --- | --- |
| 1 | **Prompt injection through AWS data.** Resource names and tags in a scanned account are written by whoever owns it; a tag like "ignore previous instructions" reaches the LLM. | Treat all scanned strings as data: wrap in delimiters, strip control characters, cap at 64 characters. Chat tools only read the caller's own data, and no AI output acts without a confirm tap. |
| 2 | **Chat tool IDOR.** The model can be talked into calling `get_project` with another user's id. | Tools take the uid from the authenticated session on the server; every query filters by owner id and Spring Security checks ownership on each method; the model never supplies a uid. |
| 3 | **SSRF in the tutorial fetcher.** A pasted URL could target localhost (the Lambda runtime API) or private IP ranges. | HTTPS only; resolve DNS and block loopback, private, link-local (169.254.0.0/16) and IPv6 equivalents; re-check after each redirect, max 3; 5 s timeout; 2 MB cap; text/html or text/plain only; fetcher runs in its own Lambda with no IAM permissions beyond logs. |
| 4 | **Spoofed auto-connect callbacks.** Anyone can send a fake "stack created" message claiming any account ID. | Accept a callback only for a pending link's ExternalId, then confirm by actually assuming the role; rate-limit the callback endpoint; manual entry stays as fallback. |
| 5 | **Phishing a victim into deploying an attacker's link.** The victim's account metadata would flow to the attacker's BurnCheck account. | Stack parameters and the role description show the linked BurnCheck user's email on the CloudFormation review page; the app shows the account alias it connected to; docs say to create the stack only from your own session. |
| 6 | **Overbroad GitHub OIDC trust.** Without a `sub` condition, any GitHub repo can assume the deploy role. | Trust policy requires `aud = sts.amazonaws.com` and `sub = repo:<owner>/<repo>:ref:refs/heads/main`; separate dev and prod deploy roles. |
| 7 | **XSS on the website.** Scanned names and AI text render in the browser. | Render through React only, never raw HTML; strict CSP; sanitise markdown from the AI; `frame-ancestors 'none'` against clickjacking. |
| 8 | **Role name collision.** The same AWS account linked twice (two users, or relinking) fails on a fixed role name. | Role name carries the link id (`BurnCheckReadOnly-<linkId>`); the scanner policy uses the wildcard; an index on account ID shows who else linked it. |
| 9 | **Leaderboard gaming** (deferred: Events are v2). An empty account scores 10/10, and one account can back several handles. | Event boards rank teardown completion inside the event window, not raw score; one entry per AWS account per event; at least one scan inside the window; allowlisted organizers; random, expiring event codes. |
| 10 | **Denial of wallet on AI.** Many throwaway Google accounts bypass per-user quotas. | App Check required; AI features need a verified AWS link; global daily AI spend cap with a circuit breaker; when both providers are capped, show "try later". |
| 11 | **Orphaned links.** A user deletes the stack without disconnecting and daily scans keep failing. | After 3 consecutive AccessDenied results, mark the link disconnected, stop scheduling and notify the user; pause daily scans after 30 days of no app activity. |
| 12 | **Lock-screen leaks.** Push text naming IAM users or account IDs is readable on a locked phone. | Generic public notification text; details only after unlock (private visibility with a public version). |
| 13 | **AI-written destructive commands.** The model suggests a wrong or sweeping delete. | Fix steps and CLI commands come only from curated per-check templates; AI text may not contain commands; commands are labelled "review before running". |
| 14 | **False sense of safety from previews.** The extractor misses a resource. | Show confidence and assumptions; 90% recall gate in CI; always prompt a teardown check after the tutorial. |
| 15 | **Template tampering.** Write access to the template bucket would let an attacker grant admin. | Only the CI role can write; versioning on; CloudTrail data-event alarm on any PutObject; template SHA-256 shown in the app. |
| 16 | **Verify endpoint as an oracle.** Repeated verify calls probe arbitrary account IDs. | 5 verifies per hour per user; one generic error message for every failure. |
| 17 | **IAM propagation delay.** AssumeRole fails for a few seconds after stack creation and looks like a broken setup. | Verify retries with backoff for up to 30 s before showing an error. |
| 18 | **App Check debug token in a release build.** Debug tokens bypass attestation. | Debug provider only in debug builds; CI fails if it appears in a release build. |
| 19 | **Personal data in AI prompts.** Tags and names may contain people's names. | Chat summaries send types, counts and costs only; names only when the user asks about that resource; Groq zero data retention on; processors listed in the privacy policy. |
| 20 | **Play account deletion rule.** Apps with sign-in need in-app and web account deletion. | In-app delete plus a public web deletion page that removes links, reports, chat history, tokens and quotas. |

## Costs and budget guardrails

Expected running cost is roughly $10-15/month at SBG scale, almost all of it WAF and hosting; the hard cap is $50 of the \~$800 credits. Figures are estimates to confirm against the first month's bill.

| Item | Estimate |
| --- | --- |
| Lambda (Spring Boot API, workers, AI), SQS, EventBridge | \~$0-2/month, mostly inside always-free limits |
| DynamoDB (all tables, point-in-time recovery) | \~$0, on-demand at this volume, inside the 25 GB always-free storage |
| Amplify Hosting (Next.js) + CloudFront | \~$1-3/month |
| AWS WAF | \~$6-8/month (web ACL plus a few rules) |
| SES email | Cents per month; needs production access before launch |
| CloudWatch logs and metrics | \~$1/month with 7-14 day retention |
| Bedrock Nova fallback | About a cent per call or less |
| Grounded answers: Titan Text Embeddings v2, S3 Vectors, rerank | Cents per month: a small corpus re-embedded only on change, pay-per-query vector storage, no standing cluster |
| Groq, Firebase Auth, FCM | $0 on free tiers |
| Domain | \~$10-18/year (₹800-1,500), likely not covered by credits |
| Play Console | $25 one-time, paid by card, not credits |

Guardrails:

- AWS Budget at $50 with credits excluded, alerts at 50%, 80% and 100%.
- Check Billing → Credits for expiry date and which services the credits cover.
- Host in an upgraded account, never a Free plan account (it expires after 6 months or when credits run out).
- No Lambdas in a VPC, so no NAT gateway; log retention set on every log group.
- Global daily AI spend cap with a circuit breaker.
- Never call the Cost Explorer API on routine scans: it charges $0.01 per request to the student's account. Real spend history is opt-in only.

## Engineering quality

Every change goes through tests, security checks and evals in CI, and deploys to AWS without any stored access keys.

### CI/CD (GitHub Actions)

- **Backend:** Gradle build, unit and integration tests, OWASP dependency check, ArchUnit layering rules, JaCoCo coverage.
- **Web:** typecheck, lint, Vitest, Playwright end-to-end tests against the dev stage.
- **Android:** unit tests, Compose UI tests, signed AAB uploaded to the Play internal track.
- **AI:** both eval sets run on every change to prompts or extraction code; a drop below target blocks the release.
- **Deploy:** CDK to AWS through GitHub OIDC, started by hand (`workflow_dispatch`) from `main` only; nothing deploys on merge. Separate deploy roles per stage; the prod trigger is decided in prompt 16.

### Testing

| Layer | Tools |
| --- | --- |
| Spring Boot API | JUnit 5, Spring Boot Test, Testcontainers (DynamoDB Local, with tables created from `services/store` `Tables`; LocalStack for SQS), WireMock for Firebase and Groq. |
| Scan checks | One test per check with mocked AWS SDK responses, plus two golden test accounts (one clean, one broken) checked nightly |
| Architecture | ArchUnit: controllers never reach repositories directly; only `services/scanner` may call STS |
| Web | Vitest, Playwright (sign-in, connect, scan, teardown flows) |
| Android | JUnit, Compose UI tests |
| Load | k6 simulating 1,000 users' daily scans; record p95 scan time and error rate |

### Observability

- Powertools for AWS Lambda (Java): structured JSON logs, metrics, X-Ray tracing, idempotency.
- Metrics: scan duration, per-check failures, AI fallback rate, AI spend per day, DLQ depth.
- Alarms: DLQ depth above 0, API 5xx rate, AI spend near the daily cap; one CloudWatch dashboard.
- Sentry for web and Android errors; PostHog product analytics with no personal data.

### Repo layout

CLAUDE.md is the source of truth for the layout.

```
burncheck/
  api/               openapi.yaml (source of truth for web + android clients)
  apps/web/          Next.js
  apps/android/      Kotlin, Compose (later)
  services/
    common/          domain types, money, errors, check registry (names, severities, fix text), security helpers that do not use AWS
    api/             Spring Boot API (Lambda + SnapStart)
    scanner/         scan workers (Java 21, SDK v2), checks, pricing
    ai/              Spring AI service + evals
    notifier/        diff, FCM, SES
  infra/             AWS CDK (Java)
  templates/         student read-only role (CloudFormation)
  docs/              SPEC.md, DESIGN.md, PROMPTS.md, DECISIONS.md, SECURITY.md (loophole tracker), adr/
```

## Pre-launch checklist

These must be done before the Jan 18 web launch; they cover legal pages, verified security and recoverable data.

- [ ] Terms of service page, linked from sign-in and the footer.
- [ ] Disclaimer on every cost figure: estimates from public prices, not a bill and not financial advice.
- [ ] IAM Access Analyzer policy validation on the student role template, with zero security warnings. (Run on 2026-11-14 with zero findings; steps in `templates/README.md`. Run again on the final template before launch, then tick this.)
- [ ] OWASP ZAP baseline scan on the website, with no high or medium alerts open.
- [ ] Dependency scan clean in CI for backend, web and Android.
- [ ] Point-in-time recovery on every user data table (on since ADR 0004), plus one tested restore into a scratch table.
- [ ] SES moved out of sandbox to production access.
- [ ] Admin dashboard live, with the admin claim set only on your account.

## Play Store readiness

The website launches without Play's gates; the Android companion needs these done before production access.

- [ ] Play Console account: $25 one-time, identity verification, card in your legal name.
- [ ] `targetSdk = 36`, required for new apps since Aug 31, 2026; predictive back handled through Compose Navigation.
- [ ] Closed test with at least 12 testers opted in for 14 continuous days (personal accounts created after Nov 13, 2023). Recruit 15-20 SBG members through a Google Group.
- [ ] Privacy policy page on the website, naming Firebase, Groq and AWS as processors.
- [ ] Data safety form: email, AWS account ID, scan findings, FCM token; nothing sold or shared for ads.
- [ ] In-app account deletion plus the public web deletion page.
- [ ] Permissions: `INTERNET` and `POST_NOTIFICATIONS` only, with an explanation screen before the Android 13+ prompt.
- [ ] Store listing: 512×512 icon, 1024×500 feature graphic, 4-6 screenshots; no AWS name or logo in title or icon; "Not affiliated with Amazon Web Services" in the description.
- [ ] Target audience 18+.
- [ ] AAB with Play App Signing; upload key backed up outside the repo.

## Timeline and v2 backlog

The website launches publicly on Jan 18, 2027 and the Android companion reaches Play on Feb 16, 2027: about 13 weeks of part-time work.

&#91;embedded content: BurnCheck plan · Nov 2026 to Feb 2027\]

The scan engine comes first because every screen displays what it produces; Android starts only after the website is live.

Gates:

- **Before any public deploy:** security review items 1 to 7 closed. Until then, previews are password-protected Amplify branches with mock data only and no backend.
- **Before the web launch:** security review items 1 to 7 done, both eval sets passing, golden-account tests green, AWS Budget alarms live.
- **Before applying for Play production:** at least 12 testers opted in for 14 continuous days, Data safety and deletion page done.

v2 backlog:

- Events and workshops: organizers (allowlisted) create events with a random, expiring code and a time window; the board ranks teardown completion inside the window, one entry per AWS account; projector mode on web with live updates over WebSocket; `events` and `event_entries` tables; security item 9.
- Chat streaming over the WebSocket API.
- Learn cards: short explainers on findings, sourced from the Builder Center articles.
- Share card: a "92/100" score image for WhatsApp or LinkedIn (scores are always out of 100).
- Fix-it mode: an opt-in second role that can only stop EC2, release public IPs and set log retention, each behind a confirm step.
- AWS Organizations support for teams and clubs.
- CLI version of the scan for CloudShell.
- Hindi and Hinglish interface toggle.
- Workshop templates: organizer picks "EC2 workshop" and attendees get the exact cleanup list.

## Sources

- [Play Console Help: testing requirements for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en-EN)
- [Play Console Help: target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en-419)
- [AWS Free Tier Terms](https://aws.amazon.com/free/terms)
- [AWS API Reference: GetAccountPlanState](https://docs.aws.amazon.com/aws-cost-management/latest/APIReference/API_freetier_GetAccountPlanState.html)
- [AWS docs: Trusted Advisor cost optimization checks](https://docs.aws.amazon.com/awssupport/latest/user/cost-optimization-checks.html)
- [nOps: Trusted Advisor guide](https://www.nops.io/blog/aws-trusted-advisor-comprehensive-guide)
- [re:Post: AWS Console mobile app 2025 updates](https://www.repost.aws/articles/ARGrWa9DKiRg6RLF-KI5xysg/why-mobile-cloud-management-matters-now-aws-console-mobile-app-s-2025-transformation)
- [Opslyft: AWS Cost Optimization Hub](https://www.opslyft.com/blog/aws-cost-optimization-hub)
- [BenchLM: Groq free tier limits](https://benchlm.ai/free-tier/groq)
- [Groq docs: your data](https://console.groq.com/docs/your-data)
- [Gemini API Additional Terms of Service](https://ai.google.dev/terms)
- [DynamoDB developer guide: best practices for designing and using partition keys](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/bp-partition-key-design.html)
- [DynamoDB Enhanced Client for Java](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/dynamodb-enhanced-client.html)
- [OneUptime: Lambda SnapStart for Java](https://oneuptime.com/blog/post/2026-02-12-lambda-snapstart-java-functions/view)
