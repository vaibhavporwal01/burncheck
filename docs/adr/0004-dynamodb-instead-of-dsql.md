# 0004: DynamoDB instead of Aurora DSQL

Date: 2026-11-22 · Status: accepted (plan approved by the owner). Supersedes the database choice in SPEC "Stack" and the `dsql` stack in ADR 0003.

## Context
AWS has refused Aurora DSQL cluster creation in the dev account since 2026-11-14 (DECISIONS #40), and prompts 9 to 13 need a database. DynamoDB already deploys in `burncheck-dev-data`. No JPA entities, Flyway migrations or repositories had been written yet, so switching costs only infra and docs.

## Decision
- **DynamoDB is the only database.** Aurora DSQL, Spring Data JPA, Hibernate, Flyway and the SQLSTATE 40001 retry are dropped.
- **Eight small tables, not one single table.** Every Lambda serves all users, so `dynamodb:LeadingKeys` cannot narrow a grant. A single table would hand every Lambda every entity. Separate tables let each role name only the tables it needs. The access patterns are below.
- **Every user-owned table has partition key `uid`.** This gives three things:
  - Ownership is a key lookup. `GetItem(uid, id)` for someone else's id returns nothing, so the API answers 404 (security rule 3) without a separate check.
  - Account deletion is one `Query(uid)` per table.
  - Per-user alternate sorts use LSIs, which are strongly consistent and stay inside the user's partition. The 10 GB per-uid limit is far away.
- **IDs:** UUIDv7 for scans and other entities, so sort keys order by time. Finding ids are UUIDv5 of `linkId|checkId|resourceKey`, so a finding keeps its id, and its fix and snooze status, across scans.
- **Definitions live in `services/store`** (`Tables`, `TableSpec`, `Keys`). `infra` builds the tables from them, so code and tables cannot drift apart. Repositories on the DynamoDB Enhanced Client go in the same module from prompt 9 on. They implement ports declared in each service's `application` package and map item beans to domain records, so domain stays free of SDK types. ArchUnit enforces two rules: only a service's `adapters` and `entry` may use `services/store`, and the store uses no service.
- **Concurrency:** conditional writes, plus `@DynamoDbVersionAttribute` where two writers can race (finding status, link counters). On `ConditionalCheckFailedException`, re-read and retry. This replaces the 40001 retry.
- **Retention by TTL**, replacing the nightly purge job:
  - scans and findings: 30 days after last seen
  - fixed findings and daily history: 12 months
  - WebSocket connections: 2 hours
- **Every user data table:**
  - on-demand billing
  - point-in-time recovery (35 days)
  - AWS-managed KMS encryption
  - deletion protection
  - `RemovalPolicy.RETAIN`
  - `DataStackTest` asserts each of these.

  The idempotency, quotas and AI cache tables keep their short-TTL setup.

| Table | Keys and indexes | Access patterns |
|---|---|---|
| `users` | `uid`. Sparse GSI `pendingDeletion` (`deletionState`, `deletionRequestedAt`) | Profile, preferences, FCM tokens. Admin user list: a GSI added with that endpoint in prompt 11 (e.g. constant `listKey`, sorted by `createdAt`), never a Scan. Unfinished deletions |
| `links` | `uid`, `linkId`. GSI `byLinkId` (keys only). Sparse GSI `byScanSlot` (`scanSlot`, `linkId`) | List, get and delete a user's links. The CloudFormation callback finds a link by id. Failure count, with 3 strikes → remove `scanSlot`. The 5-minute scan dedupe is a conditional update on `lastScanRequestedAt`. `latestScanId` pointer, credits and plan expiry. Daily scheduling: an hourly dispatcher queries the current UTC-hour slot |
| `scans` | `uid`, `scanId`. LSI `byLink` (`linkId#scanId`) | Scan by id, a link's scans newest first, status and report summary (score, burn cents per month, severity counts, coverage gaps). TTL 30 days |
| `findings` | `uid`, `findingId`. LSI `byLink` (`linkId#findingId`). Sparse LSI `fixedByLink` (`linkId#fixedAt`) | A link's findings, finding by id, snooze and re-check status writes, fixed timeline, notifier diff against the previous scan |
| `history` | `uid`, `linkDay` (`linkId#yyyy-MM-dd`) | One summary per link per UTC day: score, burn, credits, runway, saved. Queried by date range for History, the runway trend and the AI `get_history` tool. TTL 12 months |
| `records` | `uid`, `recordKey` (`TYPE#id`). Sparse GSI `adminQueue` (`queue`, `createdAt`) | Plans, AI conversations, teardowns, Act-now incidents, wrong reports, audit entries. Admin wrong-report queue |
| `reference` | `pk`, `sk` | Compact price table (prompt 10), daily USD→INR rate and the last good rate. Not user data |
| `connections` | `uid`, `connectionId` | WebSocket scan progress. ws writes the item on connect and deletes it on disconnect; the scanner queries it by uid. TTL 2 hours |

**Account deletion (`DELETE /me`, built in prompt 11):**
1. Set `users.deletionState = PENDING` (conditional, idempotent).
2. Delete links first. This stops scheduling. The scanner commits each scan with `TransactWriteItems` that includes a `ConditionCheck` on the link, so an in-flight scan cannot recreate data.
3. For every table in `Tables.ownedByUser()`: `Query(uid)` keys only, then `BatchWriteItem` deletes 25 at a time, retrying `UnprocessedItems` with backoff.
4. Delete the uid's quota keys. Idempotency rows expire within hours, and the AI cache is keyed by URL, not by user.
5. Delete the Firebase user, then the `users` item last.

A scheduled purge handler (api jar) finishes any run that stopped partway, using the `pendingDeletion` GSI. `DELETE /links/{id}` follows the same steps for one link, using the `byLink` LSIs and the `history` sort-key prefix. A test seeds two users across every table, deletes one, and checks that nothing of theirs is left and the other user is untouched.

**Least-privilege grants**, added with the code that uses them (DECISIONS #37). Each grant lists explicit actions on named table and index ARNs. Never use `grantReadWriteData` or `dynamodb:*`. `GlobalGuardsTest` rejects action wildcards, `Resource: "*"` and `Scan` on any table: every access pattern is a key or index lookup.

| Lambda | Allowed |
|---|---|
| api | Get, Put, Update, Delete and Query on users, links, scans, findings, history and records; `BatchWriteItem` and Query on connections (for deletes); Get and Query on reference; Query on the `byLinkId`, `byLink`, `pendingDeletion` and `adminQueue` indexes |
| ws | connections: Put, Delete |
| scanner | links: Get, Update, ConditionCheck. scans: Get, Update. findings: Get, Put, Update, Query, BatchWrite. history: Put. reference: Get, Query. connections: Query |
| dispatcher (prompt 12) | links: Query on `byScanSlot`; sqs:SendMessage |
| notifier | users: Get. scans: Get. findings: Query (`byLink`) |
| ai | links, scans, findings, history: Get and Query. records: Get, Query, Put, Update. reference: Get, Query |

## Consequences
- No relational queries. Every new screen must map to a key or index above, or add one. An LSI can only be added when its table is created, so add LSIs before data exists, or use a GSI later.
- Admin-wide views (overview, user list) use GSIs added with those endpoints (a GSI, unlike an LSI, can be added to an existing table). No Lambda gets `dynamodb:Scan`.
- `records` mixes several low-volume types, so ai can read audit and wrong-report items too. This is accepted for now; split a type out if its readers diverge.
- Tests use Testcontainers DynamoDB Local, creating tables from `Tables.ALL`. There is no Postgres and no nightly DSQL job.
- Cost at this scale is about $0: on-demand requests and PITR on a few MB.
- The deletion-protected, retained tables must be removed by hand if a stage is ever torn down.
