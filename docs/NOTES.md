# Build notes

One short entry per PROMPTS.md prompt: what was built, what was skipped, open questions.

## Prompt 1: API contract

- Built `api/openapi.yaml` (OpenAPI 3.1, linted with Redocly in CI). It uses problem+json, UUID ids, cursor pages, integer cents and `additionalProperties: false`. Added `gen:api` (openapi-typescript), which writes `apps/web/lib/api/schema.d.ts`, a typed `openapi-fetch` client, and a CI check that fails if the generated types drift.
- Additions not in the SPEC API table: `GET/DELETE /me` for "auth/session" (GET creates the user record on first call); `/plans` for "Save as plan"; `PATCH /act-now/{id}/steps/{stepId}` so ticked steps sync to Android; `GET /ai/conversations/{id}` so Quick Ask and the full Ask page can share a conversation; `/admin/overview|users|wrong-reports` (non-admins get 404).
- Assumptions to confirm: recheck is synchronous and, like teardown and the callback, requires an Idempotency-Key (treated as a scan trigger or webhook). Chat requires `linkId`, and `context: null` means the user removed the chip. There is no un-snooze endpoint. `DELETE /links/{id}` returns 204, and the response for "role still exists" is unspecified.
- Open: the stack's auto-connect callback must send an Idempotency-Key, so the template's custom resource has to generate one (prompt 8).
