# Security controls tracker

The 20 security areas from SPEC "Security review", with the controls in place today and the work planned for each. Areas 1 to 7 must be Closed before any public deploy (CLAUDE.md rule 10). An area is marked Closed only with a test or a config reference as evidence.

This repository is public. This file describes controls and plans, not how to defeat them. Report a suspected vulnerability privately through GitHub's "Report a vulnerability" on this repo, not in an issue.

| # | Area | Status | Controls in place (evidence) | Planned |
|---|---|---|---|---|
| 1 | AWS data passed to the AI | In progress | Resource names are cleaned and length-capped the moment they are read, and travel as untrusted display text only (`UntrustedText`, `UntrustedTextTest`, `Ec2InstanceCollectorTest`). Finding ids use the raw identifier, never the display name (`FindingIdTest`). | Quoting in prompts and tool scoping (prompt 13) |
| 2 | AI tool access to other users' data | Planned | Every user-owned table is keyed by uid, so data is read per user by key (ADR 0004). | Tools scoped to the caller's uid, with an eval (prompt 13) |
| 3 | Tutorial URL fetching | Planned | | Isolated fetcher with an address allowlist, size and time limits (prompt 13) |
| 4 | Auto-connect callbacks | Planned | | Callbacks accepted only for pending links and proven by AssumeRole (prompt 11) |
| 5 | Connecting the wrong account | In progress | The template carries the BurnCheck user's email in the role description. Connect shows that email, then the connected account's alias and masked id, before the first scan (`connect-screen.test.tsx`). | Server-side alias confirmation with `POST /links` (prompt 11, DECISIONS #41) |
| 6 | CI deploy credentials | In progress (dev closed) | GitHub OIDC, no stored keys. Trust is an exact match on audience and on GitHub's immutable subject for `main` (DECISIONS #45). The role can only assume the CDK bootstrap roles. `CicdStackTest` pins the condition and fails on any wildcard. Proven by Deploy dev runs since 2026-11-22. | A separate prod role (prompt 16) |
| 7 | Cross-site scripting | In progress | Nonce-based CSP with `strict-dynamic`, no inline scripts, `frame-ancestors 'none'` (ADR 0002; `lib/security/csp.test.ts`, `e2e/security.spec.ts`). AWS strings render as React text only. | AI answer rendering rules (prompt 13) |
| 8 | Which roles the scanner may assume | In progress | The scanner may assume only `BurnCheckReadOnly-*` roles (`ScanStackTest`). It builds its target only from the stored link, never from the queue message, and accepts only a role in the link's own account (`ScanTargetTest`). Each link has its own ExternalId. Proven on dev with a real role in a separate test account, including a wrong-ExternalId control that fails with `ACCESS_DENIED` (NOTES, prompts 9a, 9b and 10a). | Account-id index for links (prompt 11) |
| 9 | Leaderboard integrity | Deferred | | Events are v2 |
| 10 | AI spend | Planned | | Per-user quotas, a global daily cap and a circuit breaker (prompt 13) |
| 11 | Links whose role was deleted | Planned | | Stop scheduling after repeated access-denied results (prompt 12) |
| 12 | Notification content on lock screens | Planned | | Notifications carry no account or resource details (prompt 12) |
| 13 | Destructive commands in AI answers | Planned | Fix steps come only from curated templates (`CheckRegistry`); evidence never carries resource names (DECISIONS #59). | Output validation for AI answers (prompt 13) |
| 14 | Previews mistaken for the real product | Planned | Previews are password-protected and use mock data only (CLAUDE.md rule 10). | Preview banner and checks (prompt 15) |
| 15 | Template integrity | In progress | Connect shows the template's SHA-256. `ReadOnlyRoleTemplateTest` pins the template to the SPEC allowlist and the trust policy, and `lib/policy.test.ts` pins the generated web copy; CI fails on drift. IAM Access Analyzer: zero findings (2026-11-14, `templates/README.md`). | Immutable, versioned hosting with CI-only writes and change alarms (prompt 11, DECISIONS #41) |
| 16 | Account verification endpoint | In progress | The web app shows one generic message for every verify failure, and the retry time on 429 (`connect-screen.test.tsx`). | Server-side rate limit and uniform responses (prompt 11) |
| 17 | IAM propagation after connecting | Planned | | Bounded verify retries (prompt 11) |
| 18 | App Check debug token | In progress (web closed) | The debug token is used only in development with an explicit flag (`lib/firebase/client.ts`), and CI `check:release` fails if a production bundle sets it. | Android (prompt 17) |
| 19 | Personal data in AI prompts | Planned | | Prompts carry ids and quoted resource data only (prompt 13) |
| 20 | Play Store account deletion | Planned | | In-app and web deletion flow (prompts 11 and 17) |

## Repository and infrastructure controls

| Control | Status | Evidence |
|---|---|---|
| No secrets, account IDs, ARNs with account IDs or personal emails in the repo | Enforced | CI runs gitleaks over the full history on every push and PR (`.gitleaks.toml`), and CLAUDE.md rule 11 requires placeholders such as `<dev-account-id>`. |
| Least-privilege roles per Lambda | Enforced | Each function has its own role with exact actions on exact tables; infra tests pin them and ban `dynamodb:Scan` (`ScanStackTest`, `GlobalGuardsTest`). |
| Read-only access to student accounts | Enforced | 36 read-only actions, no wildcards (`ReadOnlyRoleTemplateTest`); only the scanner may assume student roles. |
| Kill switch | Enforced | A soft switch is read before every AssumeRole, and a hard deny-all policy is ready to attach (`ScanStackTest`). |
| CDK bootstrap policy | Dev: default policy; prod: planned | Prod is bootstrapped with a narrower execution policy before its first deploy (DECISIONS #39, prompt 16). |
| Dev APIs before areas 1 to 7 close | Exception until prompts 11 and 12 | The dev APIs serve no data: the HTTP API has no routes and the WebSocket API refuses connections (`WebSocketHandlerTest`). Both are throttled, and no web build points at them until auth lands. |
