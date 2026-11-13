# BurnCheck design system

Figma file: https://www.figma.com/design/vJkr7k8KLa85nThBIiQJ1R

This file is the source of truth for tokens. Use the Figma links at the bottom for layout details of a screen. Fetch one screen at a time, because the Figma MCP has a call limit.

## 1. Look and feel

- AWS-console style: dense, calm, navy surfaces, thin borders, small radii.
- Ember is the brand and primary action color. Mint means fixed or saved. Amber, red and blue carry severity or info meaning only.
- Money, counts, ARNs, regions and ids use Geist Mono with `tabular-nums`.
- No surface gradients, no glass blur, no emoji, no drop shadows except on the Quick Ask launcher, popovers and dialogs.

## 1a. Logo

- **Mark:** a navy terminal tile. Two dim output lines, a prompt chevron `>`, and the cursor is an ember flame with a check cut into it. The tile stays navy in light mode, because it's an app icon.
- **Wordmark:** `~/burncheck` in Geist Mono Medium. The `~/` is `text/tertiary` and the rest is `text/primary`.
- **Files in `brand/`:**

| File | Use |
|---|---|
| `mark.svg` | the full tile |
| `logo-dark.svg`, `logo-light.svg` | lockups |
| `favicon.svg`, `favicon.ico` | simplified tile: chevron and flame only, readable at 16px |
| `apple-touch-icon.png`, `icon-192.png`, `icon-512.png` | PWA and manifest icons |
| `android-foreground.svg`, `android-background.svg` | adaptive icon layers, with the background #161D26 |

- **Figma:** Logo 3:152, Logo/Mark 3:156.

## 1b. Money

- AWS bills credits in USD, so **USD is the default everywhere**. INR is a display option.
- All money is integer USD cents. Compute totals from cents and round only for display.
- One helper formats everything: `formatMoney(cents, currency, rate?)` in `apps/web/lib/money.ts`. `rate` (USD to INR) is required only for INR. Balances pass a balance option.
- Format:
  - Monthly amounts (`/mo`) and summary tiles: whole dollars at or above $10 (`$148`), cents below $10 (`$8.45`).
  - Balances (credits left, credits total) always show cents (`$142.18`).
  - Monthly suffix: `/mo` (`$33/mo`).
  - INR: whole rupees with Indian grouping (`₹12,460`, `₹1,24,600`), and the tooltip says "estimate".
- Required test cases:

| Input | Output |
|---|---|
| `(14833, 'USD')` | `$148` |
| `(845, 'USD')` | `$8.45` |
| `(14218, 'USD')` as a balance | `$142.18` |
| `(14833, 'INR', 84)` | `₹12,460` |
| `(148333, 'INR', 84)` | `₹1,24,600` |

- Always use Geist Mono with `tabular-nums`.
- **Currency toggle** (component set 27:36, variants `Currency=USD` and `Currency=INR`):
  - Sits in the web top bar, left of the region selector.
  - Also appears in the Settings "Display currency" card and on Android More, in the Currency row.
- Hovering any USD amount on web shows the INR value in a tooltip.

## 2. Color tokens

| Token | Dark | Light |
|---|---|---|
| bg/canvas | #0F141A | #F4F5F7 |
| bg/surface | #161D26 | #FFFFFF |
| bg/raised | #1F2732 | #FFFFFF |
| bg/inset | #0B0F14 | #ECEEF1 |
| border/subtle | #28303B | #DFE2E7 |
| border/strong | #414A57 | #C4C9D1 |
| text/primary | #EDEFF3 | #0F141A |
| text/secondary | #B1B8C4 | #424A57 |
| text/tertiary | #7C8594 | #6F7885 |
| text/on-brand | #190B06 | #190B06 |
| ember/solid | #FF5B37 | #F9532E |
| ember/soft | #33190F | #FFEDE8 |
| ember/text | #FF8062 | #C8371A |
| ember/border | #5A2A1C | #F6C2B4 |
| mint/solid | #2FE5A7 | #12B886 |
| mint/soft | #0F2D25 | #E2F7EF |
| mint/text | #55EDB9 | #0B7F5C |
| mint/border | #1C5A46 | #A9E5D0 |
| amber/solid | #FFB224 | #E89B0C |
| amber/soft | #30250F | #FFF3D9 |
| amber/text | #FFC555 | #9A6400 |
| red/solid | #FF4D6A | #E5294B |
| red/soft | #35151C | #FFE7EB |
| red/text | #FF7A90 | #C01835 |
| blue/solid | #42B4FF | #006CE0 |
| blue/soft | #10243D | #E5F1FD |
| blue/text | #5CC0FF | #006CE0 |

Usage:
- **Severity:** Critical = red, High = ember, Medium = amber, Low = blue, Fixed = mint. Badges use the `soft` background with the matching `text` color.
- **Links** use `blue/text`.
- **Primary button:** `ember/solid` background with `text/on-brand`.
- **Mint button:** `mint/solid` with `text/on-brand`. Use it only for "I fixed it, re-check" and savings actions.
- **Danger button:** `red/soft` background with `red/text`.
- **In light mode,** `bg/surface` and `bg/raised` are both white, so raised elements need the `border/subtle` border to separate them.

### CSS variables (paste into `apps/web/app/globals.css`)

```css
:root {
  --bg-canvas: #F4F5F7;  --bg-surface: #FFFFFF; --bg-raised: #FFFFFF; --bg-inset: #ECEEF1;
  --border-subtle: #DFE2E7; --border-strong: #C4C9D1;
  --text-primary: #0F141A; --text-secondary: #424A57; --text-tertiary: #6F7885; --text-on-brand: #190B06;
  --ember-solid: #F9532E; --ember-soft: #FFEDE8; --ember-text: #C8371A; --ember-border: #F6C2B4;
  --mint-solid: #12B886;  --mint-soft: #E2F7EF;  --mint-text: #0B7F5C;  --mint-border: #A9E5D0;
  --amber-solid: #E89B0C; --amber-soft: #FFF3D9; --amber-text: #9A6400;
  --red-solid: #E5294B;   --red-soft: #FFE7EB;   --red-text: #C01835;
  --blue-solid: #006CE0;  --blue-soft: #E5F1FD;  --blue-text: #006CE0;
}
.dark {
  --bg-canvas: #0F141A;  --bg-surface: #161D26; --bg-raised: #1F2732; --bg-inset: #0B0F14;
  --border-subtle: #28303B; --border-strong: #414A57;
  --text-primary: #EDEFF3; --text-secondary: #B1B8C4; --text-tertiary: #7C8594; --text-on-brand: #190B06;
  --ember-solid: #FF5B37; --ember-soft: #33190F; --ember-text: #FF8062; --ember-border: #5A2A1C;
  --mint-solid: #2FE5A7;  --mint-soft: #0F2D25;  --mint-text: #55EDB9;  --mint-border: #1C5A46;
  --amber-solid: #FFB224; --amber-soft: #30250F; --amber-text: #FFC555;
  --red-solid: #FF4D6A;   --red-soft: #35151C;   --red-text: #FF7A90;
  --blue-solid: #42B4FF;  --blue-soft: #10243D;  --blue-text: #5CC0FF;
}
```

Map these to Tailwind color names (`bg-canvas`, `bg-surface`, `text-primary`, `ember`, `ember-soft`, and so on) and to the shadcn variables (`--background` = bg/canvas, `--card` = bg/surface, `--popover` = bg/raised, `--primary` = ember/solid, `--primary-foreground` = text/on-brand, `--border` = border/subtle, `--ring` = blue/solid, `--destructive` = red/solid). Use next-themes with `attribute="class"`, default theme `dark`, and system theme enabled.

## 3. Type

Fonts: Geist (UI) and Geist Mono (numbers and code), loaded through the `geist` package.

| Style | Size / line height | Weight | Tracking |
|---|---|---|---|
| Display/XL | 56 / 60 | 600 | -2.5% |
| Display/L | 40 / 46 | 600 | -2% |
| Heading/L | 28 / 34 | 600 | -1.5% |
| Heading/M | 20 / 28 | 600 | -1% |
| Heading/S | 16 / 24 | 600 | -0.5% |
| Body/M | 14 / 22 | 400 | 0 |
| Body/S | 13 / 20 | 400 | 0 |
| Label/M | 13 / 18 | 500 | 0 |
| Label/S | 12 / 16 | 500 | 0 |
| Overline | 11 / 16 | 500, uppercase | +6% |
| Mono/XL | 44 / 48 | 500 | -2% |
| Mono/L | 28 / 32 | 500 | -1% |
| Mono/M | 14 / 20 | 400 | 0 |
| Mono/S | 12 / 16 | 400 | 0 |

Display styles are for the landing page only. App screens start at Heading/L for the page title.

## 4. Shape and layout

- **Radii:** badge 6, button 8 (large button 10), card 12 (Android 14), pill 99.
- **Borders:** 1px `border/subtle` on cards and table rows. `border/strong` on inputs and on hover.
- **Web shell:** sidebar 248px, top bar 56px, content padding 28px top and 32px sides. Designed at 1440px, and must hold at 1280px.
- **Sidebar (top to bottom, as in Figma 12:786):** logo, account switcher, nav (Home, Inventory, Plan, Ask, History; then an "Account" group with Settings and Admin), credits runway card, and the account menu at the bottom. The theme toggle lives in the account menu and in Settings.
- **Top bar (left to right):** `›` breadcrumb, scan status ("Scanned 4 min ago · 17 regions"), currency toggle, region selector, search, Scan now (primary), notifications bell.
- **Spacing scale:** 4, 8, 12, 16, 20, 24, 32, 40, 48.
- **Android:** 412 x 892 frame, bottom nav with 5 tabs (Home, Inventory, Plan, Ask, More) as in Figma, 16px screen padding.

## 5. Components

Build these once in `apps/web/components/ui` (shadcn base, restyled) and `apps/web/components/bc`:

| Component | Variants | Figma node |
|---|---|---|
| Logo, Mark | | 3:152, 3:156 |
| Button | Primary, Primary large, Secondary, Secondary large, Ghost, Mint, Danger | 3:164, 3:169, 3:174, 3:179, 3:184, 3:189, 3:194 |
| Severity badge | Critical, High, Medium, Low, Fixed | 3:201, 3:205, 3:209, 3:213, 3:217 |
| Sidebar nav item | default, active | 3:225, 3:230 |
| Android tab item | default, active | 3:236, 3:242 |
| Quick Ask launcher (web) | | 20:25 |
| Quick Ask FAB (Android) | | 20:29 |

Also needed (see the screens): stat card, finding row, data table, fix-steps list with copyable CLI block, runway chart, scan progress list, empty state, toast, dialog.

Icons: `lucide-react`, 16px in dense rows and 20px in nav, stroke width 1.75.

## 6. Quick Ask

Purpose: ask the AI from any screen without leaving it.

**Web**
- A launcher pill is fixed at the bottom right (24px from the edges) on every signed-in screen except the full Ask page. It shows a sparkles icon, "Ask BurnCheck" and a `Ctrl J` key hint (`⌘ J` on macOS).
- Click or Ctrl/Cmd+J opens a slide-over panel on the right: 420px wide, full height, `bg/raised`, with a left border. Esc closes it, and focus returns to the launcher.
- Panel header: title, an "Open full chat" link (goes to `/ask` with the same conversation) and a close button.
- Under the header, a context chip shows what the AI can see, for example "Home" or "Finding: Idle NAT Gateway". The user can remove the chip.
- Body: 3 or 4 suggested questions that depend on the page, then the message list. The input is pinned to the bottom. Enter sends, Shift+Enter adds a new line.
- No streaming in v1. After sending, show a "thinking" state in the message list; the full answer arrives in one HTTP response (about 1-2 s). The MSW mock returns a full answer after an 800 ms delay.
- The panel sends `{ page, findingId?, resourceId? }` as context. The server checks ownership of every id before using it.

**Android**
- A 56px ember FAB sits above the bottom nav on Home, Inventory, Plan and More (not on the Ask tab). It opens a bottom sheet (about 85% height) with the same context chip, suggestions and input.

## 7. Screens (Figma links)

Base link: `https://www.figma.com/design/vJkr7k8KLa85nThBIiQJ1R?node-id=`
Append the node id from the table, for example `...?node-id=12-786`.

### Web

| Screen | Route | Dark | Light |
|---|---|---|---|
| Landing | `/` | 14-671 | 18-2254 |
| Connect AWS | `/connect` | 14-808 | 18-2476 |
| First scan | `/connect/scan` | 14-1017 | 18-2597 |
| Home | `/app` | 12-786 | 18-628 |
| Finding detail | `/app/findings/[id]` | 12-1035 | 18-965 |
| Inventory | `/app/inventory` | 12-1409 | 18-1149 |
| Plan | `/app/plan` | 13-524 | 18-1459 |
| Ask (full chat) | `/app/ask` | 13-757 | 18-1712 |
| Teardown | `/app/teardown` | 13-1045 | 18-1886 |
| Act now | `/app/act-now` | 13-1268 | 18-2100 |
| History | `/app/history` | 14-1285 | 18-2781 |
| Settings | `/app/settings` | 14-1538 | 18-2995 |
| Admin | `/admin` | 14-1820 | 18-3184 |
| Quick Ask panel open | overlay | 21-1366 | 21-1852 |
| Setup guide, CloudFormation tab | `/connect` drawer | 29-1777 | 29-2291 |
| Setup guide, Manual IAM tab | `/connect` drawer | 29-2012 | 29-2500 |

**Setup guide drawer.** The "New to AWS?" card at the top of the Connect AWS right column opens it.
- Layout: 560px wide, full height, `bg/raised`, over a 55% black scrim.
- Header: title and an Esc hint.
- Method tabs: CloudFormation (recommended) or Manual in IAM console.
- "Before you start" box: root or admin needed, the role is free, AWS Academy Learner Lab and AWS Educate can't create roles.
- 6 numbered steps, each with a mono console-path chip where it helps.
- "If something goes wrong": amber mono error name, then the fix.
- "Remove access anytime" section.
- Footer: Open AWS CloudFormation, or Copy policy JSON on the manual tab.

### Android (build later)

| Screen | Dark | Light |
|---|---|---|
| Welcome | 15-55 | 18-4233 |
| Connect AWS | 15-114 | 18-4274 |
| Scanning | 15-199 | 18-4321 |
| Home | 15-326 | 18-4401 |
| Finding detail | 15-400 | 18-4494 |
| Inventory | 15-522 | 18-4554 |
| Plan | 15-638 | 18-4643 |
| Ask | 15-736 | 18-4725 |
| Act now | 15-809 | 18-4789 |
| Teardown | 15-896 | 18-4849 |
| More | 15-1018 | 18-4928 |
| Widgets and alerts | 15-1092 | 18-5015 |
| Quick Ask sheet | 21-2754 | 21-2938 |
| Setup guide sheet | 30-546 | 30-658 |

Foundations (tokens and type specimen): node 18-5627. Components page root: node 3-2.

## 8. If the Figma MCP limit runs out

Export each web frame as PNG from Figma (select the frame, then Export, 1x) into `docs/design/web/<screen>-dark.png` and `<screen>-light.png`. Claude Code can read these images directly. Tokens come from this file, so the screenshots are only needed for layout.
