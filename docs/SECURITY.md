# Security loophole tracker

Status of the 20 loopholes in SPEC "Security review: loopholes and fixes" (the full description and fix for each live there). Items 1 to 7 must be closed before any public deploy. Mark an item Closed only with a test or a config reference in the Evidence column.

| # | Loophole | Status | Evidence |
|---|---|---|---|
| 1 | Prompt injection through AWS data | In progress (ingest side) | `UntrustedText` (services/common) strips control and invisible format characters, including bidi overrides, and caps names at 64 code points the moment collectors read them (`UntrustedTextTest`, `Ec2InstanceCollectorTest`). It is for display and AI only; finding ids use the raw identifier (`FindingIdTest`). Still open: delimiting in prompts and chat tool scoping (prompt 13). |
| 2 | Chat tool IDOR | Open | |
| 3 | SSRF in the tutorial fetcher | Open | |
| 4 | Spoofed auto-connect callbacks | Open | |
| 5 | Phishing a victim into deploying an attacker's link | In progress (web) | Template puts the BurnCheck user email in the role description (`templates/burncheck-readonly.yaml`); Connect shows the email on the waiting card and the connected account alias plus masked id before the first scan (`connect-screen.test.tsx`). Server-side alias check: prompt 11 (with `POST /links`; moved from prompt 8, DECISIONS #41). |
| 6 | Overbroad GitHub OIDC trust | In progress (dev done and proven) | `infra` `CicdStack`: trust is `StringEquals` on `aud = sts.amazonaws.com` and GitHub's immutable subject `sub = repo:vaibhavporwal01@175123863/burncheck@1456253166:ref:refs/heads/main` (numeric owner and repo ids, so a re-created repo with the same name cannot match; DECISIONS #45). The role can only assume the three CDK bootstrap roles. `CicdStackTest` pins the exact condition and fails on any wildcard. Deployed 2026-11-22; proven by Deploy dev run 45018652374 on `main` (success), after run 45016529994 was refused because the old name-form `sub` did not match. Still open: the separate prod role (prompt 16). |
| 7 | XSS on the website | Open (partial) | Nonce-based CSP with `strict-dynamic`, no `unsafe-inline` scripts, `frame-ancestors 'none'` (ADR 0002; `lib/security/csp.test.ts`, `e2e/security.spec.ts` checks headers and zero violations on main routes). AWS strings render as React text only. Still open: AI answer sanitisation (prompt 13). |
| 8 | Role name collision | In progress | Template names the role `BurnCheckReadOnly-<LinkSuffix>`; the scanner role may assume only `arn:aws:iam::*:role/BurnCheckReadOnly-*` (`ScanStackTest.theOnlyStsPermissionIsAssumeRoleOnStudentReadOnlyRoles`). A real role with a link suffix is deployed in the test-student account and refuses a dev administrator who holds the ExternalId (NOTES, prompt 8). The scanner builds its target only from the stored link, never the queue message, and refuses any role that is not `arn:aws:iam::<12 digits>:role/BurnCheckReadOnly-<suffix>` in the link's own account (`ScanTargetTest`). Proven on dev 2026-11-23 (NOTES, prompt 9a): the deployed scanner assumed `BurnCheckReadOnly-dev-test-student` with the link's ExternalId (CloudTrail: session `burncheck-dev-test-student`, 900 s, OK), and the same role refused a link with a wrong ExternalId (scan `FAILED`/`ACCESS_DENIED`). Still open: the account-ID index (prompt 11). |
| 9 | Leaderboard gaming | Deferred (Events are v2) | |
| 10 | Denial of wallet on AI | Open | |
| 11 | Orphaned links | Open | |
| 12 | Lock-screen leaks | Open | |
| 13 | AI-written destructive commands | Open | |
| 14 | False sense of safety from previews | Open | |
| 15 | Template tampering | In progress | Connect shows the template SHA-256. `ReadOnlyRoleTemplateTest` (services/common) pins template = SPEC allowlist and the trust policy; `lib/policy.test.ts` pins the generated JSON to the template; CI fails on drift in either. IAM Access Analyzer: zero findings on both policies (2026-11-14, `templates/README.md`). Still open: immutable versioned S3 hosting of the template, write access for CI only, and the PutObject alarm (prompt 11, with the quick-create link; moved from prompt 8, DECISIONS #41). |
| 16 | Verify endpoint as an oracle | In progress (web) | Every verify failure shows one generic message, and 429 shows the retry time (`connect-screen.test.tsx`). Server-side rate limit and uniform responses: prompt 11 (with `POST /links/{id}/verify`). |
| 17 | IAM propagation delay | Open | |
| 18 | App Check debug token in a release build | In progress (web done) | Web: debug token only when `NODE_ENV=development` and `NEXT_PUBLIC_APPCHECK_DEBUG=true` (`lib/firebase/client.ts`); CI `check:release` fails if the production bundle assigns `FIREBASE_APPCHECK_DEBUG_TOKEN`. Android: later. |
| 19 | Personal data in AI prompts | Open | |
| 20 | Play account deletion rule | Open | |

## Other tracked items

Not part of the 20 SPEC loopholes, but must be resolved before the stage they name.

| Item | Status | Evidence |
|---|---|---|
| CDK bootstrap execution role is `AdministratorAccess` | Accepted for dev; **open for prod** | Dev bootstrapped 2026-11-14 with the default policy (DECISIONS #39). Prod must pass a narrower `--cloudformation-execution-policies` to `cdk bootstrap` before its first deploy (prompt 16). |
| Dev HTTP and WebSocket APIs are public before loopholes 1 to 7 are closed (CLAUDE.md rule 10) | Known exception until prompts 11 and 12 | Deployed 2026-11-14 in `burncheck-dev-app`. They expose no data and no functionality: the HTTP API answers every `/v1/*` path with a 404 problem response (no routes until prompt 11), WebSocket `$connect` returns 401 (`WebSocketHandler`, `WebSocketHandlerTest`), and both stages are throttled to 20 rps with a burst of 40. Firebase auth and App Check arrive in prompt 11 (HTTP) and prompt 12 (WebSocket). **No web build may point at these URLs until then.** |

