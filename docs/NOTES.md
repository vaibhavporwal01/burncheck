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

## Prompt 3: App shell, Quick Ask, Landing

- Built the signed-in shell (`/app/*` and `/admin`), matching Figma 12:786 at 1280 and 1440 in both themes. Sidebar: logo, account switcher with a masked account id, nav, credits runway card, and an account menu with the Dark/Light/System theme toggle. Top bar: breadcrumb, scan status, currency toggle, region selector, search (`/` focuses it), Scan now (an Idempotency-Key per click, toast mock) and the bell. Quick Ask follows DESIGN.md 6: launcher everywhere except `/app/ask`, Ctrl/Cmd+J, a 420px Radix dialog (focus trap, Esc, focus back on the launcher), a removable context chip (sends `context: null`), page-aware suggestions, a "thinking" state, and a mock full answer after 800 ms. The conversation lives in a store that the Ask page will reuse. The Landing page follows Figma 14:671. Placeholder pages fill the nav routes until prompts 4 and 5.
- Tests: 53 Vitest tests (shortcut, Esc and focus return, Shift+Enter, null context, text-only rendering of AI output, route-to-context mapping) and 7 Playwright tests (shortcut, focus trap, Open full chat, theme toggle and persistence, System theme). CI now has a `web-e2e` job.
- Docs over Figma: the panel uses `bg/raised` (Figma: surface). Landing prices go through `formatMoney` (`$73/mo`, not `$73.00`). The landing copy leaves out the permission count: Figma says "30 actions", SPEC says 36, and rule 1 says it must be read from the template, which arrives in prompt 8. Prompt 8 should add the count back from the template. The runway card colour follows SPEC thresholds (blue when ok, amber under 14 days, red under 7). Figma shows 28 days in amber.
- Skipped or deferred: "Add an AWS account" is disabled until `/connect` (prompt 6). Landing "Docs", "Privacy" and "Terms" links are left out until those pages exist (prompt 16). "Scanner source on GitHub" only shows when `NEXT_PUBLIC_SOURCE_URL` is set. Chat goes through a swappable `chatTransport` that calls the mock directly; prompt 4 moves it onto MSW.
