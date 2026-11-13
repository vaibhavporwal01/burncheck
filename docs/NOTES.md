# Build notes

One short entry per PROMPTS.md prompt: what was built, what was skipped, open questions.

## Prompt 1: API contract

- Built `api/openapi.yaml` (OpenAPI 3.1, linted with Redocly in CI). It uses problem+json, UUID ids, cursor pages, integer cents and `additionalProperties: false`. Added `gen:api` (openapi-typescript), which writes `apps/web/lib/api/schema.d.ts`, a typed `openapi-fetch` client, and a CI check that fails if the generated types drift.
- Additions not in the SPEC API table: `GET/DELETE /me` for "auth/session" (GET creates the user record on first call); `/plans` for "Save as plan"; `PATCH /act-now/{id}/steps/{stepId}` so ticked steps sync to Android; `GET /ai/conversations/{id}` so Quick Ask and the full Ask page can share a conversation; `/admin/overview|users|wrong-reports` (non-admins get 404).
- Assumptions to confirm: recheck is synchronous and, like teardown and the callback, requires an Idempotency-Key (treated as a scan trigger or webhook). Chat requires `linkId`, and `context: null` means the user removed the chip. There is no un-snooze endpoint. `DELETE /links/{id}` returns 204, and the response for "role still exists" is unspecified.
- Open: the stack's auto-connect callback must send an Idempotency-Key, so the template's custom resource has to generate one (prompt 8).

## Prompt 2: Tokens, theme, base components

- Built the DESIGN.md tokens as CSS variables (dark and light, plus a `.light` scope), mapped to Tailwind v4 (`@theme inline`) and to shadcn variable names. Also built the type scale (`text-heading-l` and so on), radii, next-themes (class, default dark, system on) and Geist fonts. Components: Logo/Mark (from `brand/mark.svg`), Button (5 variants × md/lg = the 7 Figma buttons), SeverityBadge, NavItem, StatCard, DataTable (keyboard sortable), EmptyState, Toast (sonner), Dialog (Radix), CurrencyToggle (per-user persisted zustand store), and `Money` with an INR hover tooltip. `lib/money.ts` covers all DESIGN.md 1b cases. The `/dev/components` page shows both themes.
- Docs over Figma, as CLAUDE.md requires: Figma's Mint button is soft (mint-soft background, mint text) but DESIGN.md says `mint/solid` + `text/on-brand`, so it's solid. Figma icons are 2px stroke and nav icons 18px; DESIGN.md says 1.75 stroke and 20px in nav. **Please confirm which you want for the Mint button.**
- shadcn CLI not run: the components are written by hand in the shadcn style (cva, Radix, `cn`), which avoids pulling in its default palette. Guard tests: no raw hex in `components/` and `app/`, and the `public/` brand files must be byte-identical to `brand/`.
- `formatMoney(0, 'USD')` renders `$0` (balance: `$0.00`). DESIGN.md didn't specify. INR is unavailable until `GET /fx/usd-inr` is wired in prompt 4.
