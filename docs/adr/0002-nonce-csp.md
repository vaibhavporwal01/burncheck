# 0002: Nonce-based CSP set in proxy.ts

Date: 2026-11-13 · Status: accepted (decided with the owner before prompt 6)

## Context
SPEC loophole 7 (XSS) asks for a strict Content Security Policy. Scanned resource names, tags and AI answers all end up in the browser. PROMPTS.md prompt 6 says "strict CSP in next.config". But a static header can't be strict for scripts: Next.js and next-themes inject inline `<script>` tags, so a static policy would need `script-src 'unsafe-inline'`, which lets an injected script run.

## Decision
- `apps/web/proxy.ts` (Next 16's replacement for middleware) builds the CSP for every page request (`lib/security/csp.ts`), with a fresh 128-bit nonce each time:
  - `script-src 'self' 'nonce-…' 'strict-dynamic'`, with no `'unsafe-inline'`, and `'unsafe-eval'` in development only. `'strict-dynamic'` lets the trusted Firebase SDK load reCAPTCHA and gapi.
  - `style-src 'self' 'unsafe-inline'`, because sonner and reCAPTCHA inject `<style>` elements at runtime. Adding a nonce would make browsers ignore `'unsafe-inline'`. Style injection is a much smaller risk than script injection.
  - `frame-ancestors 'none'`, `object-src 'none'`, `base-uri 'self'`, `form-action 'self'`. `connect-src` and `frame-src` are limited to `'self'` plus the exact Firebase, App Check and reCAPTCHA endpoints.
- Next.js reads the nonce from the request header. The root layout passes it to next-themes' inline script.
- The other security headers (HSTS, nosniff, Referrer-Policy, X-Frame-Options, Permissions-Policy, COOP `same-origin-allow-popups` for the Google popup) stay in `next.config.ts`.
- `cacheComponents` and `partialPrefetching` are off: nonce pages must render on each request (partial prerendering can't carry a per-request nonce).
- Zod 4 probes `new Function` for a faster parser. `lib/zod.ts` sets `jitless: true`, and ESLint forbids importing `zod` directly.

## Consequences
- Pages render dynamically. Fine on Amplify SSR at our scale, but there's no CDN caching of HTML.
- Every new third-party script or endpoint must be added to `lib/security/csp.ts`, and the Playwright security spec fails on any CSP violation.
- `lib/security/csp.test.ts` checks the policy's shape, and `e2e/security.spec.ts` checks the headers and that no violations occur on the main routes.
