# BurnCheck web app

Loaded when working under apps/web. The root CLAUDE.md still applies.

## Design rules

- Use only the tokens in `docs/DESIGN.md`, through CSS variables. **No raw hex in components.**
- Look and feel: AWS-console style, dense, calm, navy surfaces. Ember is the brand/action color, Mint means "fixed / saved", severity colors carry meaning only.
- Avoid the generic AI look: no gradients on surfaces, no glassmorphism, no emoji in the UI, no oversized rounded cards.
- Numbers (money, counts, ARNs, regions) use Geist Mono with `tabular-nums`.
- Every screen must work in both dark and light, at 1280px and 1440px wide, and be keyboard accessible (WCAG AA).
- Money:
  - Store and compute in integer USD cents; never use floats for money.
  - Compute totals from cents; round only for display.
  - USD is the default display. INR is display-only, uses the cached daily rate, and is labelled an estimate. Use the shared `formatMoney(cents, currency, rate?)` helper (rate required only for INR; rules and test cases in DESIGN.md 1b), never ad-hoc formatting.
- Logo and icons come from `brand/` (see DESIGN.md 1a). Don't redraw them.
- Quick Ask is global: the launcher appears on every signed-in screen, and Ctrl/Cmd+J opens it from anywhere. See DESIGN.md.
