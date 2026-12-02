# Decisions

Resolved open questions. The repo docs (CLAUDE.md, SPEC.md, DESIGN.md, PROMPTS.md) already reflect these and are the source of truth. Bigger architecture decisions go in `docs/adr/`.

## 2026-11-13: docs review

1. **Repo layout:** CLAUDE.md wins (`apps/web`, `services/{common,api,scanner,ai,notifier}`, `infra`, `templates`, `api/openapi.yaml`); SPEC's "worker" is `services/scanner`, and only scanner may call STS (ArchUnit).
2. **Chat streaming:** not in v1; show a "thinking" state and return the full answer over HTTP (MSW mock: 800 ms delay); streaming over the WebSocket API is v2.
3. **Shell layout:** follow Figma; sidebar = logo, account switcher, nav, credits card, account menu (theme toggle); top bar = breadcrumb, scan status, currency toggle, region selector, search, Scan now, bell.
4. **Money:** `formatMoney(cents, currency, rate?)`, with rate required only for INR; /mo amounts and tiles show whole dollars at or above $10 and cents below; balances always show cents; INR shows whole rupees with Indian grouping; totals are computed from cents.
5. **Plan screen:** AI tutorial cost preview only; runway lives in the sidebar card, the Home tile and the History chart, served by `GET /credits/runway`.
6. **Fixed status:** the only path is "I fixed it, re-check" (`POST /findings/{id}/recheck`); "Mark as expected" is a snooze with a reason; there is no "mark fixed".
7. **Events/workshops:** out of the v1 web launch; moved to the v2 backlog, removed from the sidebar, API and data model.
8. **Permissions:** add `iam:ListAccountAliases`, `sagemaker:DescribeEndpoint`, `sagemaker:DescribeNotebookInstance`, `cloudformation:ListStacks`, `cloudformation:DescribeStacks`, `tag:GetResources` (36 total); UI reads the count from the template at build time.
9. **Score:** always out of 100; the share card (v2) says "92/100", never "10/10".
10. **Kill switch:** both; soft = SSM parameter checked before every AssumeRole, hard = deny-all policy created detached by CDK and attached only in an emergency (runbook step).
11. **Deploys:** no public deploy until loopholes 1-7 are closed; the post-prompt-6 preview is a password-protected Amplify branch with mock data only.
12. **Android nav:** 5 tabs (Home, Inventory, Plan, Ask, More) plus the Quick Ask FAB on Home, Inventory, Plan and More.
13. **Remaining features:** Report a wrong finding in prompt 4; "Group by project" toggle on Inventory in prompt 5 with its backend in prompt 13; Learn cards and Share card are v2.
14. **Secrets:** SSM Parameter Store SecureString only.
15. **Idempotency:** the client sends an `Idempotency-Key` (UUID per click); the server also dedupes scan triggers per link within 5 minutes.
16. **Docs:** keep `docs/adr/` and `docs/SECURITY.md` (loophole tracker); no ARCHITECTURE.md, since the SPEC covers it.
17. ~~**DB tests:** Testcontainers Postgres plus a nightly job against dev DSQL.~~ Superseded by #44: Testcontainers DynamoDB Local.

## 2026-11-13: Grounded answers (RAG)

18. **Grounded answers:** Ask answers concept and how-to questions from a curated knowledge base (AWS docs and pricing pages for the 26 checked services, plus our fix guides), with a citation per claim, and refuses when retrieval confidence is low. It combines with the account tools in one answer. Built in prompt 13, not before.
    - Embeddings: Bedrock Titan Text Embeddings v2. Vector store: Amazon S3 Vectors (OpenSearch Serverless rejected on cost).
    - Retrieval: hybrid (vector + BM25 keyword, reciprocal rank fusion), top 20 reranked to 5. S3 Vectors has no keyword search, so the BM25 index is a file in S3 built at ingestion.
    - Chunking about 500 tokens with 50 overlap. Re-ingested weekly via EventBridge Scheduler, re-embedding only changed chunks.
    - Eval set 3: 50 golden questions (recall@5, citation accuracy, faithfulness), run in CI for `services/ai`.

## 2026-11-13: answers after the prompt 1-5 build

19. **Mint button:** solid `mint/solid` with `text/on-brand` (DESIGN.md), not Figma's soft variant.
20. **Runway colour:** follows SPEC "States to design": blue when fine, amber under 14 days, red under 7. Figma frames are updated to match.
21. **Re-check** (`POST /findings/{id}/recheck`) is synchronous and requires an `Idempotency-Key`.
22. **No un-snooze** endpoint in v1.
23. **Auto-connect callback:** the CloudFormation template generates the `Idempotency-Key` for `POST /links/callback` (prompt 11; moved from prompt 8, see #41).
24. **Export report** on Home is a CSV of open findings (formula-escaped, money as decimal USD from integer cents).
25. **Per-screen commits** stay as they are for review.
26. **Permission count:** the number comes from `templates/burncheck-readonly.yaml` (36 actions per SPEC). Figma copy says 36 to match SPEC. The web UI reads the count from the template at build time (`pnpm gen:policy`); the template was pulled forward into prompt 6, see #28.

## 2026-11-13: prompt 6 (sign-in, Connect AWS, first scan, setup guide)

27. **CSP:** a per-request nonce set in `apps/web/proxy.ts`, not a static header (ADR 0002). Costs: `cacheComponents` and `partialPrefetching` are off and pages render dynamically.
28. **Role template pulled forward** from prompt 8: `templates/burncheck-readonly.yaml` exists now with the 36 SPEC actions, an allowlist test and generated policy JSON. The auto-connect callback custom resource is still prompt 8.
29. **Manual IAM setup uses a custom trust policy** naming only the exact scanner role ARN with this link's ExternalId (same as the template), never "Another AWS account". It ends at the existing 12-digit account ID fallback, not a role-ARN paste. `Link.scannerRoleArn` was added to the API for this. SPEC "Setup guide" updated.
30. **Mock sign-in** (`NEXT_PUBLIC_AUTH_MODE=mock`) is for tests and previews only and the app refuses to start with it unless API mocking is on.

## 2026-11-14: prompt 7 (backend skeleton and infra)

31. **Region: `ap-south-1` (Mumbai)** for everything. Checked with read-only calls on 2026-11-14 (DSQL was also checked, then dropped by #44): `aws bedrock list-inference-profiles` lists `apac.amazon.nova-lite-v1:0`. Nova Lite is reached through that `apac.` cross-region inference profile, so a fallback AI call may be processed in another APAC region. Prompt 13 must grant Bedrock on the profile and its member regions, and prompt 16's privacy policy must say so.
32. **Scanner role ARN is stage-specific.** The dev role is `burncheck-dev-scanner` (the scanner Lambda's execution role, fixed name). The prompt 8 trust policy and `Link.scannerRoleArn` must name the dev ARN while we run on dev. Prod gets its own role and ARN later (prompt 16), so a link made against dev cannot be assumed by prod. Never rename the role: every student trust policy names it exactly.
33. **Scanner concurrency:** capped at 2 with `maxConcurrency` on the SQS event source. No reserved concurrency on any function, because a new account may have only 10 concurrent executions in total.
34. **Deploys are manual only.** `.github/workflows/deploy-dev.yml` runs on `workflow_dispatch`, from `main`, with a typed confirmation. This replaces SPEC's earlier "dev on merge to main". The deploy role ARN is a repository variable (`AWS_DEPLOY_ROLE_ARN`), not a secret. The job has no GitHub `environment`, because that would change the OIDC subject away from `ref:refs/heads/main`.
35. **Secrets are created by hand, not by CDK.** CloudFormation cannot create SecureString parameters. CDK fixes the names (`/burncheck/<stage>/groq/api-key`, `/burncheck/<stage>/firebase/service-account`) and grants one Lambda `ssm:GetParameter` on each exact name. Lambdas read them at runtime, never through environment variables.
36. **Soft kill switch values:** `/burncheck/<stage>/kill-switch/scanner` is `off` when scans are allowed. The scanner (prompt 9) must stop on any other value and when the read fails.
37. **IAM grants arrive with the code that uses them.** Prompt 7 grants only logs, the SQS consume, the kill switch read, the STS scope and the two secret reads. DynamoDB access and Bedrock invoke are added in prompts 9, 11 and 13, as explicit actions on named tables (#44, ADR 0004).
38. **Java base package `com.burncheck`**, with `com.burncheck.<service>.{domain,application,adapters,entry}`. No HTTP routes exist until prompt 11 (the contract has no health path), and the skeleton handlers fail closed (ADR 0003).

## 2026-11-14: first dev deploy

39. **CDK bootstrap execution role:** dev (`burncheck-dev`, ap-south-1) was bootstrapped with the default CloudFormation execution policy, `AdministratorAccess`, on `cdk-hnb659fds-cfn-exec-role`. Reason: our stacks create IAM roles and policies, so any working execution policy is close to admin anyway, and only this account's principals (and in CI only the `main`-branch deploy role) can reach it. **Prod must be bootstrapped with a narrower `--cloudformation-execution-policies` before its first deploy** (prompt 16). The bootstrap stack has termination protection on.
40. **(Superseded by #44.) Aurora DSQL is blocked in the dev account, and the cluster has its own stack.** The first deploy of `burncheck-dev-data` failed on 2026-11-14: AWS returned "Aurora DSQL can't create the cluster. Contact AWS Support for more details". It was not a quota (single-Region limit 20, 0 clusters) or a permissions error. The cluster moved to a new stack, `burncheck-dev-dsql` (termination protection on, cluster retained on delete), so the three DynamoDB tables in `burncheck-dev-data` can deploy now. The DSQL stack is not deployed until AWS Support enables cluster creation. Nothing depends on DSQL until prompt 11.

## 2026-11-14: prompt 8 (student role template)

41. **The auto-connect callback and S3 template hosting move from prompt 8 to prompt 11.** Both depend on API endpoints that do not exist yet (`POST /links/callback` receives the callback; `POST /links` builds the quick-create URL that needs a hosted template). Building them with those endpoints lets them be tested end to end. Until then the template creates one IAM role and nothing else, and no new resources are added to `burncheck-dev`. The server-side parts of loopholes 5, 15 and 16 move with them.
42. **The allowlist test lives in Gradle.** `ReadOnlyRoleTemplateTest` in `services/common` pins the template to the SPEC list and pins the trust policy. `apps/web/lib/policy.test.ts` keeps only the web-copy checks (generated JSON and explanations).
43. **Dev test link.** One real role exists for scanner testing: stack `BurnCheckReadOnly` in the `burncheck-test-student` account (never `burncheck-dev`), role `BurnCheckReadOnly-dev-test-student`, trusting `burncheck-dev-scanner` with an ExternalId. The email parameter is the placeholder `dev-test@burncheck.invalid`. The ExternalId is kept in `.local/test-student-link.env` on the owner's machine (git-ignored), not in SSM and not in the repo. Details in `templates/README.md`.

## 2026-11-22: DynamoDB replaces Aurora DSQL

44. **DynamoDB is the only database** (ADR 0004). DSQL was still blocked eight days after #40, and nothing used it yet. Eight user data tables (users, links, scans, findings, history, records, reference, connections) are defined in `services/store` and built by `burncheck-dev-data`: on-demand, PITR, AWS-managed KMS, deletion protection, retained, TTL where items expire. Every user-owned table is partitioned by `uid`. The `dsql` stack, JPA, Flyway and the 40001 retry are gone. Persistence ports and repositories still arrive with prompts 9 to 12; the owner chose infra and docs only for this change.

## 2026-11-22: deploy role trusts GitHub's immutable OIDC subject

45. **The deploy role's `sub` condition uses GitHub's immutable subject.** The first "Deploy dev" run (2026-11-22, run 45016529994) failed with "Not authorized to perform sts:AssumeRoleWithWebIdentity". CloudTrail showed GitHub sending `repo:vaibhavporwal01@175123863/burncheck@1456253166:ref:refs/heads/main`, because the repo has `use_immutable_subject: true`, while the role expected `repo:vaibhavporwal01/burncheck:ref:refs/heads/main`. The trust now matches the immutable form exactly (still `StringEquals`, no wildcards, main only). It is stricter than the name form: a deleted and re-created repo or account with the same name gets new ids and cannot match. If the repo is ever transferred, update `StageConfig.GITHUB_SUBJECT_PREFIX`. The role cannot fix its own trust, so this change is deployed from a laptop with `cdk deploy burncheck-dev-cicd --exclusively`.

## 2026-11-23: prompt 9a (scan engine core)

46. **The dev test link's ExternalId lives where every link's does: on its `links` item.** SPEC "Data model" and ADR 0004 already store each link's ExternalId on the `links` item, so the dev proof uses that path and no test-only one.
    - `scripts/dev/seed-test-link.sh` reads `.local/test-student-link.env` and writes the item to `burncheck-dev-links`. The table is KMS-encrypted and has PITR.
    - The value goes through jq's environment and a mode-600 temp file under `.local/`, deleted on exit. It never appears in argv or output.
    - At scan time the scanner reads it with `GetItem`, holds it in `ExternalId` (redacted `toString`) and passes it only to `sts:AssumeRole`.
    - It is in no environment variable, no SSM parameter and no code, so there was no new secret to create. This answers the open question from prompt 8 (NOTES).
    - The test user is the fixed uid `dev-test-student`, so CloudTrail in the test-student account shows the session `burncheck-dev-test-student`.
47. **Prompt 9 ships as two PRs.**
    - 9a (`feat/scan-engine-core`): store items, the lease, kill switch, STS, region fan-out, coverage gaps, the check registry types, 3 checks (root MFA, CloudTrail off, running EC2) and the scanner's DynamoDB grants. It is deployed and proven on the test-student account.
    - 9b (`feat/scan-checks`): the other 23 checks. No new grants and no infra change: checks use only the assumed student session.
    - Findings, history, WebSocket progress and link failure strikes are persisted in prompt 12 ("the worker writes results"). Prices are filled in prompt 10.
48. **A scan is owned through a fenced lease, not a status flip.**
    - A delivery takes the scan with a conditional `UpdateItem`: `status = QUEUED`, or `RUNNING` with `leaseUntil < now`. It stores a fresh `attemptId` and `leaseUntil = now + timeout + 1 min`.
    - Every later write by that delivery requires `attemptId = mine`, so a worker whose lease was taken over cannot overwrite the newer attempt.
    - Temporary failures release the lease (back to `QUEUED`) before asking SQS to retry. A crashed worker's lease simply expires.
    - This fixes a plan-review bug: with a plain `QUEUED → RUNNING` flip, the retry of a throttled scan would find `RUNNING`, ack, and leave the scan stuck.
49. **Scan queue visibility timeout is 6× the scanner timeout (60 min)**, per AWS guidance for SQS event sources, pinned by `ScanStackTest`. A retried message therefore reappears after about 60 min, and with 3 receives it reaches the DLQ after about 3 h. The lease (11 min) has always expired by then. Prompt 12 may shorten retries with `ChangeMessageVisibility`, which needs a new grant.
50. **The scanner's DynamoDB access today is two actions on two tables:** `GetItem` on `links` and `UpdateItem` on `scans`. Table ARNs are built from `Tables` names, not imported across stacks. The rest of ADR 0004's scanner set arrives with prompt 12.

## 2026-11-23: prompt 9a proof on dev

51. **`root-mfa` cannot tell "root has no password" from "root has a password but no MFA".**
    - `iam:GetAccountSummary` reports only `AccountMFAEnabled`, `AccountAccessKeysPresent` and `AccountSigningCertificatesPresent` for root.
    - Whether root has a password is only in the IAM credential report. That needs `iam:GenerateCredentialReport`, which is not a read-style action and which `ReadOnlyRoleTemplateTest` would reject, plus `iam:GetCredentialReport`.
    - Whether an account uses Organizations centralized root access needs `iam:ListOrganizationsFeatures` or `organizations:*`, and it only answers from the management account.
    - None of these is in the 36-action allowlist, and none will be added without the owner's approval (CLAUDE.md rule 1).
    - On the dev proof this flagged CRITICAL on `burncheck-test-student`, an Organizations member account whose root has probably never had a password.

    **Plan for PR 9b**, with no new permission:
    - `root-mfa` becomes HIGH, renamed "Root user MFA not confirmed". The finding says "AWS reports no MFA on the root user" and has a first **verify** step: "If this account was created inside an AWS Organization and nobody ever set a root password, root cannot sign in. Check with the account owner or the management account's IAM › Root access management. Otherwise add MFA now."
    - If `AccountAccessKeysPresent` is 1, root credentials provably exist, so `root-mfa` stays CRITICAL. In that case the separate `root-access-keys` check (9b) also fires.
    - `CheckRegistry.VERSION` goes to 2, because the check now flags differently.

## 2026-11-29: Lambda HTTP client and logging

52. **Every Lambda ships one HTTP client (url-connection), and the scanner logs SDK output to nowhere (`slf4j-nop`).**
    - AWS SDK 2.59 made `apache5-client` the default, and it pulled in `httpclient5`, `httpcore5` and `slf4j-api` 1.7.36 with no binding. That is about 2.1 MB of unused jars in the scanner, plus a "Failed to load class StaticLoggerBinder" notice at every init.
    - `burncheck.lambda-conventions` excludes `apache-client`, `apache5-client` and `netty-nio-client` for every Lambda. Its `verifyLambdaZip` check fails the build if any Apache HTTP client, HttpComponents or Netty jar is in a zip, so a new transitive dependency cannot bring one back silently.
    - `slf4j-nop` instead of `slf4j-simple`: our own lines already go to stdout in a fixed, redacted format (CLAUDE.md rule 4). SDK debug and warning output could carry request details we have not reviewed, so dropping it is the safe default. If we ever need SDK logs to debug something, switch to `slf4j-simple` at WARN on purpose.
    - The nop version must match the SDK's `slf4j-api` line: 1.7.x looks for `StaticLoggerBinder`, and a 2.x binding is invisible to it. The pin and that comment are in `gradle/libs.versions.toml`.
    - The api Lambda is unaffected: Spring Boot brings logback with `slf4j-api` 2.x.

## 2026-11-29: prompt 9b (the remaining checks)

53. **A check can report more than one severity, and a check can be planned.**
    - `CheckDefinition` has a usual severity plus the set a finding may have. `Findings.of` refuses any other severity, so a check cannot drift from its registry entry.
    - `root-mfa` is built as #51 planned: "Root user MFA not confirmed", HIGH, with a verify step first, and CRITICAL when `AccountAccessKeysPresent` is 1.
    - `CheckStatus.PLANNED` checks are registered (their permissions stay checked against the template) but not run. `CheckRegistry.VERSION` is 2.
54. **`iam-user-mfa` is "IAM user MFA not confirmed", MEDIUM, with a verify step.** It has the same blind spot as #51: without `iam:GetLoginProfile` (not in the allowlist, and not added) a console user and a keys-only user look the same. No new permission.
55. **Never-used regions (`new-region-resources`) is PLANNED until prompt 12.** "Never used" needs the account's scan history, which is persisted from prompt 12. The registry holds all 26 SPEC checks: 25 active and 1 planned (`CheckRegistryTest`). The landing page still says "26 checks" (NOTES, carried to prompt 16).
56. **`credits-runway` reads the Free plan only, by expiry date.**
    - HIGH when the plan is `EXPIRED` or ends within 7 days, MEDIUM within 14 days, otherwise no finding. These match SPEC's runway card (amber at 14 days, red at 7). There are no dollar thresholds: without a burn rate, "$5 left" says nothing.
    - Evidence carries remaining credits as exact USD cents (BigDecimal from the API's double, USD only) and the expiry date. The projected run-out date comes with pricing in prompt 10.
    - The AWS docs do not say whether `GetAccountPlanState` reports promotional credits. Free plan accounts cannot have them, and paid-plan promo credits need Billing or Cost Explorer access that the role does not have. So paid-plan accounts are not checked and get a coverage note (#57).
57. **Known limits are coverage notes, shown with the scan results.** A note is a fixed limit of a check; unlike a gap it never makes a scan PARTIAL. They are in `CheckRegistry.NOT_CHECKED`, stored as ids on the scan item (`coverageNotes`) and returned as `Report.notChecked`.
    - `s3-acl-not-checked`: public access granted only through bucket ACLs is not checked (needs `s3:GetBucketAcl`). New buckets have ACLs off by default.
    - `elasticache-serverless-not-checked`: only node-based clusters are listed (`DescribeCacheClusters`).
    - `eks-opensearch-count-only`: EKS clusters and OpenSearch domains are found and counted, not inspected (`List*` only).
    - `promo-credits-not-checked`: added only when the account is not on the Free plan or its plan could not be read.
58. **Log groups that never expire are one finding per region, not per group.** Lambda and other services create many groups; hundreds of LOW findings would bury everything else. Evidence has the count and stored bytes.
59. **Resource names are never evidence.** Names are set by whoever controls the account, so they reach findings only as the cleaned display name (`UntrustedText`). Fix steps use `<name>` for it, `<region>` for the region, and any other placeholder maps to an evidence key (`<instance-id>` from `instanceId`; `FixSteps`). Every check test asserts its placeholders resolve, which removed three CLI lines that could never be filled (old key id, log group name, CloudTrail trail name).
60. **ArchUnit does not resolve third-party classes from the classpath** (`archunit.properties` in the shared fixtures). The layer rules match package names only. Resolving pulled in thousands of SDK model classes and ran the scanner's test JVM out of heap. `LayerRulesTest` still catches Spring, AWS SDK, Lambda and JPA use from domain.

## 2026-11-30: deploy workflow builds once and fails per step

61. **Deploy dev builds once, synthesizes once, and gives each step its own timeout.**
    - The steps are: Gradle build (tests and Lambda zips, 12 min), `cdk synth --verbose` to `cdk.out` (5 min), `cdk diff --app cdk.out` (5 min), `cdk deploy --app cdk.out --progress events` (20 min). The job limit is 50 min.
    - Diff and deploy read the synthesized assembly, so the CDK app runs once and diff shows exactly what deploy applies. Before, each `cdk` command re-ran the app through Gradle.
    - The app's Gradle call no longer uses `-q`, so synth logs show Gradle's tasks. A hang now fails in its own step with a log, instead of silently using the whole job (NOTES, run 46280683265).
    - `scripts/ci/gradle-setup.sh` prints the runner's CPU, memory and disk. It pins the Gradle daemon heap for CI (`-Xmx2g`, metaspace 768 MiB, heap dump on OOM) in the Gradle user home, then prints the heap the daemon actually got.
    - Runner size varies: CI run 46299906533 got 2 CPUs and about 8 GB, Deploy dev run 46301779732 got 4 CPUs and about 16 GB. 2 GiB is sized for the small one. The Kotlin daemon inherits the Gradle heap, and test JVMs, the CDK app's JVM and jsii's Node share the rest. A bigger heap could push the runner into swap, which would look like a silent hang.
    - The regular CI job runs the same CLI synth with a placeholder account (`000000000000`) and no AWS credentials. A synth that breaks or hangs on a GitHub runner then shows up on the PR, not at deploy time.

## 2026-12-02: prompt 10a (pricing and runway)

62. **Scan clients were already reused; what was added is proof and a timing log.**
    - `SessionClients` has built one SDK client per service and region per scan, sharing one HTTP client, since 9a. The 9b NOTES line saying "each read opens a new client" was wrong and is corrected.
    - `SessionClientsTest` pins it: same instance for the same service and region, one build under 32 parallel first calls, every request through the one HTTP client, which is closed once.
    - Every scan logs one `timings:` line: lease, link, kill switch, assume, read, price, checks and finish in ms, the region-list time, and the three services with the most summed call time. Service names and numbers only (CLAUDE.md rule 4).
    - SDK clients stay per scan because the credentials are per scan. A client shared across scans would carry one student's session into the next scan's objects.
63. **The price table is one DynamoDB item per region and service on `reference`.**
    - Keys are `pk = PRICES#<region>` and `sk = <service>`, with `prices: {key → nano-USD per unit}`, `fetchedAt` and `format` (1). A scan reads its regions with one `Query` each, never a `Scan`, and the largest item (EC2, about 800 types) stays far under 400 KB.
    - Prices are integer nano-USD, because the Price List gives up to 10 decimals. A month is 730 hours (AWS's convention), and amounts round to cents once, half up (`UnitPrice`).
    - The scanner caches the table for 1 hour per Lambda instance and reads it lazily, never at SnapStart init. If it cannot read the table, the scan still finishes, unpriced, with the `price-unavailable` note.
64. **The weekly pricing job (`burncheck-dev-pricing`) reads the Price List in our account only.**
    - It runs every Monday at 02:00 UTC from EventBridge Scheduler, on the SnapStart alias, from the scanner package. The rules live with the estimates that read them.
    - 23 queries per region (`PriceCatalog`) cover every commercial region the SDK knows. Usage types are matched without their irregular region prefix, every rule checks the unit, and two products for one key keep the higher price.
    - A service is written only when all of its queries succeeded, so a failed read keeps last week's item. Any failure fails the invocation after the rest are written, and the `pricing-job-failed` alarm fires.
    - Its role has `pricing:GetProducts` on `*` (the action has no resource-level permissions) and `dynamodb:PutItem` on `reference`. No STS, no student access, and `ScanStackTest` pins it.
65. **What each credit burner costs, and the ranges' bounds** (`Estimates`). These are assumptions about a student account, and changing one changes what students see.
    - Exact: EC2 (Linux on-demand by type), EBS volume (size × type price), RDS (instance by engine and Single/Multi-AZ, plus allocated storage for gp2/gp3/io1/io2/standard), ElastiCache (nodes × node price), SageMaker notebook, idle public IPv4, log groups (stored GiB × standard storage).
    - NAT gateway: hours, plus 0 to 100 GB processed.
    - ALB, NLB, GWLB: hours, plus 0 to 1 capacity unit all month. Classic: hours, plus 0 to 100 GB.
    - Snapshots: 0 to full size, because snapshots are incremental.
    - EKS: $0.10 to $0.60 an hour (standard to extended support; `ListClusters` cannot see the version).
    - SageMaker endpoint: count × ml.t2.medium to ml.g4dn.xlarge (the config is not readable).
    - OpenSearch domain: 1 × t3.small.search to 3 × r6g.large.search (domains are only listed).
    - OpenSearch Serverless: 0.5 + 0.5 to 1 + 1 OCU per collection, which over-counts collections that share an encryption key.
    - Not priced: Aurora storage (billed by use), RDS engines other than MySQL, PostgreSQL, MariaDB and Aurora, EBS provisioned IOPS and throughput, NAT and load balancer data beyond the bounds above.
66. **The point value is the low end, the runway uses the high end, and a range is always shown (owner's rule).**
    - `estimatedMonthlyCents`, `burnMonthlyCents` and every other point value are the low end, as the contract and mocks already had it.
    - The runway projects from the high end of the burn, so the run-out date is the worst case and students are warned early. `Runway.burnBasis` is `exact` or `rangeHigh`, with `dailyBurnRange` beside it.
    - Wherever a cost or total is a range, the API sends the range and the UI shows both ends (`MoneyRange`), never the low end alone. The runway is labelled "Based on the high end of your burn" on Home, History and the sidebar card, so the numbers on screen reconcile.
    - The contract gained optional ranges beside every scan-derived monthly cost: history points, teardown items, burn by service, inventory and ungrouped totals, projects, re-check savings, fixed events and the saved total.
67. **`credits-runway` flags by projected run-out, at 14 and 7 days or fewer.**
    - The scan runs every check with prices, adds up the burn, projects the runway (`Runway.project`, services/common), and only then runs `credits-runway` (`ScanEvaluation`).
    - HIGH when the plan has expired or runs out in 7 days or fewer, MEDIUM in 14 or fewer. "Runs out" is the earlier of the plan's end date and its credits used up at the high-end burn.
    - The contract's "under 14 / under 7" now reads "14 / 7 or fewer", matching SPEC's "amber at 14 days, red at 7" and the 9b check.
    - `CheckRegistry.VERSION` is 3, and the title is "Free plan runs out soon".
    - The scan item stores `burnLowCents`, `burnHighCents`, `burnBasis`, `runwayOn` and `runwayDaysLeft`. Paid-plan accounts get a burn and no run-out date (their credits are not readable, #56).
    - New conditional coverage note `price-unavailable` (on `credits-runway`): added when a credit-burner finding has no price, so the burn and runway leave it out.
68. **FX is prompt 10b, and `GET /fx/usd-inr` is wired in prompt 11.** The API has no routes and no Firebase or App Check auth until prompt 11, and the contract marks the route as authenticated. 10b builds the daily job, the cached rate with its last-good fallback and the read use case, and prompt 11 adds the controller behind auth with every other route.

## 2026-12-02: prompt 10b (FX, throttling, priming, public repo)

69. **The USD to INR rate is fetched daily by `burncheck-dev-fx` and cached with a last-good fallback.**
    - The source is Frankfurter (ECB reference rates), `https://api.frankfurter.dev/v1/latest?base=USD&symbols=INR`: free, no key, nothing about the user sent. The legacy `.app` domain now redirects, so the new one is used directly.
    - Fetching: HTTPS only, no redirects, 5 s timeout, 4 KB body cap. The JSON must be exactly `base=USD` with one `INR` number. The rate must be between 1 and 1000, and the published date at most 7 days old (the ECB skips weekends and holidays).
    - One `reference` item (`pk=FX`, `sk=USD-INR`) holds the rate as a decimal string, never a float, with its date and `fetchedAt`, plus `lastAttemptAt` and `lastAttemptOk`. A failed day updates only the attempt fields, so clients get the last good rate with `stale=true` (contract `FxRate`).
    - `FxJobHandler` is plain Java in the api package (no Spring). It runs at 16:30 UTC and fails the invocation when the rate was not refreshed, so `fx-job-failed` fires.
    - Its role has `GetItem`, `PutItem` and `UpdateItem` on `reference` only. `GetUsdInrRate` is ready, and the route is wired with auth in prompt 11 (#68).
70. **The pricing job reads 2 regions at a time, retries up to 10 times, and runs one retry pass.**
    - The first dev run lost 10 of 360 reads to Price List throttling at 4 regions in parallel with the default 3 attempts (NOTES, prompt 10a).
    - Now: `PARALLEL_REGIONS` is 2, the pricing client uses adaptive retry with `maxAttempts` 10, and every pair that still fails gets one more try, one at a time, after the parallel pass. Only pairs that fail twice are reported, and the log line counts the retries.
    - Expected run time stays well inside the 15-minute timeout (3 min 41 s at 4 regions).
71. **The scanner primes the student-session code paths at init (SnapStart).**
    - `ScanPriming` runs every collector once through `SessionClients.forPriming`: fixed dummy credentials (`ASIAPRIMING…`, valid nowhere) and `PrimingHttpClient`, an in-memory client that answers an empty 200.
    - That warms client builders, endpoint rules, SigV4 signing and request marshalling before the snapshot.
    - Rules:
      - no real AWS call, no network (no socket, no DNS), no real credential (the environment's provider chain is never consulted), and no student account;
      - nothing kept after priming, since every client is closed;
      - SDK randomness uses `SecureRandom`, which Lambda reseeds on restore;
      - every exception is swallowed, so priming can never fail init.
    - `ScanPrimingTest` proves it: a recording `ProxySelector` (consulted before any JDK URL connection) sees nothing, and a control test shows it does see a real attempt. Every request is signed with the dummy key, and every scanned service was exercised.
    - Own-account clients (DynamoDB, SSM, STS) are not primed; their first calls stay real and post-restore.
72. **The repo is public, so CI scans every commit for secrets and real account ids.**
    - The `secrets` job installs a pinned gitleaks release, checked against its published SHA-256 (no marketplace action), and scans the full history with redacted output on every push and PR, docs-only included.
    - `.gitleaks.toml` adds two rules to the defaults: a 12-digit account id inside an ARN, and any standalone 12-digit number. Only documented placeholders and test fakes are allowlisted, and two default-rule false positives are matched narrowly by content.
    - `.gitleaksignore` lists only the two findings already in public history (no values). CLAUDE.md rule 11: never commit account ids, ARNs with account ids, emails or secrets; use placeholders; never add to `.gitleaksignore`.
    - `docs/SECURITY.md` now describes controls in place and planned work per area, without step-by-step detail on open gaps, and points to private vulnerability reporting.
    - Web mock data no longer uses a real person's name or site, and commits use the GitHub noreply address.
73. **Public git history stays as it is; no rewrite.** The owner decided on 2026-12-02 to keep three things in history:
    - the owner's personal email as the author address of the 117 commits before 10b;
    - the dev account id in one ARN in a web mock, added in `8b27c68` and removed in `e6bcf9b` (2026-11-13);
    - the 4 Co-Authored-By trailers (`7a03ebc`, `8f416a8`, `1b03784`, `53816e9`).

    Why:
    - The repo was already public, so clones, forks and GitHub's cached `refs/pull/*` would keep the old history anyway.
    - A rewrite would change every hash from 2026-11-13 on and break links to commits and PRs.
    - None of the three is a credential.

    New exposure is stopped instead:
    - commits use the GitHub noreply address;
    - CI scans every commit for secrets and real account ids (#72);
    - `.gitleaksignore` keeps exactly the two known fingerprints.

    This closes the prompt 16 history item.


## 2026-12-02: after the 10b deploy

74. **The scanner primes only in a SnapStart snapshot init.**
    - `ScanPriming.primeIfSnapStart` runs priming only when `AWS_LAMBDA_INITIALIZATION_TYPE` is exactly `snap-start`. On `on-demand`, `provisioned-concurrency`, a missing value or anything else, it logs `scan priming: skipped` and does nothing.
    - Why: on dev, priming (#71) took the scanner's init from 2.8–3.3 s to 8.3–8.8 s (NOTES, "Measured on dev, 10b"). A snapshot init can run much longer and no scan pays for it. An on-demand init, though, is capped at 10 s. If SnapStart were ever off (a stage or region without it, or a config change), priming would leave about 1.2 s of headroom, and a slower SDK init or a new collector would make every cold start time out.
    - Without priming, an on-demand init is the old 2.8–3.3 s, and the first scan runs the SDK paths cold (41 s against 18 s, as in 10a). That is slower but correct.
    - `ScanPrimingTest` covers both paths: `snap-start` primes every collector with no network, and five other values skip.
