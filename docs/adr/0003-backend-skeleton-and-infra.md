# 0003: Backend skeleton and infra layout

Date: 2026-11-14 · Status: accepted (plan approved by the owner before prompt 7)

## Context
Prompt 7 turns the empty Gradle modules into real services and adds the CDK app. Three things needed a decision: how the clean-architecture rules are enforced while the layers are still empty, how a Gradle module becomes a Lambda, and how the infrastructure is split into stacks.

## Decision
- **Layer rules are code, shared from one place.** `LayerRules` lives in the `testFixtures` of `services/common`, and each service has a one-line `ArchitectureTest` that calls `LayerRules.checkService("<name>")`. The rules: domain depends on no outer layer and no framework (Spring, AWS SDK, Lambda runtime, JPA); application does not depend on adapters or entry; adapters do not depend on entry; a service does not depend on any package of another service; `common` depends on no service and no framework.
- **The rules allow empty layers, and a self-test proves they bite.** `LayerRulesTest` runs each rule against deliberately wrong fixture classes and asserts a violation. Without it, an empty layer and a broken rule look the same.
- **Entry may depend on adapters** (it wires them). Spring is allowed in application for now; only domain and `common` are framework-free.
- **One Lambda package format.** The `burncheck.lambda-conventions` plugin adds `lambdaZip` (classes at the root, jars in `lib/`), built reproducibly so the CDK asset hash changes only when code does. The `infra` module pulls the four zips through a Gradle configuration, so `cdk synth` always builds what it deploys.
- **One construct for every function.** `ServiceFunction` sets Java 21, arm64, SnapStart on published versions, a `live` alias, a per-function role that starts with log access only, a 14-day log group, no VPC and no reserved concurrency. Every trigger targets the alias, because SnapStart does not apply to `$LATEST`.
- **Five stacks per stage,** split by blast radius and change rate: `cicd` (OIDC provider, deploy role), `ops` (budget, alerts topic), `data` (DSQL, DynamoDB; termination protection on), `scan` (queue, DLQ, scanner, both kill switches; the only stack with access to student accounts), `app` (HTTP and WebSocket APIs, AI, notifier).
- **Skeleton handlers fail closed.** WebSocket `$connect` returns 401, the scan queue handler reports every message as failed (so it reaches the DLQ and alarms), and the API has no routes. A half-built system that is deployed by mistake does nothing instead of something unauthenticated.
- **CDK tests assert the security properties,** not snapshots: the exact STS resource, the hard-deny policy attached to nothing, the exact OIDC condition, no Secrets Manager, no SecureString or secret-looking env var, SnapStart and log retention everywhere, `maxConcurrency` 2.

## Consequences
- A layer violation fails `./gradlew build` in the module that caused it.
- Adding a Lambda means one `ServiceFunction` call, and the global guard tests cover it automatically.
- `cdk synth` needs Node (jsii) and builds all four service packages first, so it takes longer than a plain synth.
- The API package includes embedded Tomcat (about 21 MB zipped) so `bootRun` works locally. Trimming it is an option if cold starts need it after SnapStart.
- Tests run with the feature flags from `infra/cdk.json`, so they check the same templates `cdk synth` produces.
- Cross-stack references (the alerts topic used by the scan stack's alarm) create CloudFormation exports, which fixes the deploy order: `ops` before `scan`.
- **Update 2026-11-14:** the DSQL cluster moved out of `data` into its own stack, `dsql`, after AWS refused cluster creation in the dev account (DECISIONS #40). There are now six stacks per stage.
- **Update 2026-11-22:** DynamoDB replaced Aurora DSQL and the `dsql` stack was removed (ADR 0004). Five stacks per stage again; `data` holds every table.

