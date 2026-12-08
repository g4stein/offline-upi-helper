# Design: SwadeshPay v2

Requirements: [requirements.md](requirements.md). References such as R5.3 point there.

## 1. Visual direction: "Bahi-khata"

The ledger book is a familiar object across India: a cream page, red cover and ruled lines,
with entries written in dark ink. SwadeshPay uses that as its visual language:

- **Cream paper** background, **ledger red** for the brand and the main action, **ink** for text.
- A payment is shown as a **ledger entry**: UPI ID on the left, amount right-aligned in large
  tabular figures, with a thin red margin rule on the left of the card.
- Ruled lines appear only as dividers between entries and in empty space, never behind text
  (R5.6).
- Status is a **stamp**: an outlined, slightly rounded label with an icon and a word ("Paid",
  "Not sure", "Check this"). It reads like a rubber stamp in a ledger and never relies on colour
  (R5.3).

Red usually means "error" in payment apps. To avoid that confusion:
- Errors and warnings are amber with a triangle icon and a written heading, never red alone.
- Red is used only for the brand mark and the single primary button on each screen.

Things the design will not do: gradients, glass effects, glowing blobs, emoji icons, stock
illustrations, 3D mascots, confetti, carousels or marketing slogans.

## 2. Design tokens (`design/tokens.json`)

All values below are checked by `tools/build_tokens.py` (R2.3). Measured contrast ratios:

| Token | Light | Dark | Used for |
| --- | --- | --- | --- |
| `paper` | `#F7F1E3` | `#15110D` | page background |
| `card` | `#FFFBF2` | `#211A14` | cards, sheets |
| `ink` | `#1E1A16` | `#EDE4D3` | body text: 15.4 / 14.9 on paper |
| `ink-soft` | `#4F453B` | `#C4B7A4` | secondary text: 8.3 / 9.5 on paper |
| `rule` | `#8C7B63` | `#8D7D68` | borders, dividers: 4.0 / 4.3 on card |
| `ledger` | `#8A1C1C` | `#F0A08E` | brand, primary button |
| `on-ledger` | `#FFF8EC` | `#2A0F0A` | text on primary button: 8.8 / 8.6 |
| `ok` | `#1D5236` | `#93D3AC` | "Paid" stamp text: 8.8 / 9.9 on card |
| `warn` / `warn-paper` | `#6B4100` / `#FBE9C6` | `#F3CB7E` / `#3A2A10` | warnings: 7.4 / 9.0 |
| `focus` | `#1F4FA8` | `#9DB8FF` | focus ring, 3 px: 6.8 / 9.6 on paper |

**Type.** IBM Plex Sans for text, IBM Plex Sans Devanagari for the hidden Hindi preview, IBM
Plex Mono for UPI IDs. All are open-source (SIL OFL) and bundled, so no font is downloaded at run time.
The site currently bundles only the Latin subsets of Plex Sans and Plex Mono; Devanagari is added
when Hindi ships.

| Role | Size (sp / px) | Weight | Line height |
| --- | --- | --- | --- |
| Amount | 40 | 600, tabular figures | 1.15 |
| Title | 28 | 600 | 1.25 |
| UPI ID | 22 | 500 mono | 1.35 |
| Body | 18 | 400 | 1.5 |
| Small (minimum) | 16 | 400 | 1.5 |

Easy view adds one step to every size (R8.1).

**Space and shape.** 4-point grid: 8, 12, 16, 24, 32, 48. Radius 12 for buttons and fields,
16 for cards, 999 for stamps. Primary button height 56. Minimum target 48 (R6.1).

**Motion.** `fast` 150 ms, `base` 200 ms, `slow` 250 ms, easing `cubic-bezier(0.2, 0, 0, 1)`.
Everything is off under system "Remove animations" or `prefers-reduced-motion` (R9.1).

**Generation.** `tools/build_tokens.py` (standard-library Python) reads `design/tokens.json` and
writes:
- `web/src/styles/tokens.css`: CSS variables for light, and dark under `[data-theme=dark]` only,
  because the site always opens in light (R2.5).
- `app/src/main/java/dev/g4stein/swadeshpay/ui/theme/Tokens.kt`: Compose colour and size constants.

CI runs `build_tokens.py --check`, which fails if generated files differ or any contrast pair
fails.

## 3. Landing page (`web/`)

**Stack.** Vite, React 19, TypeScript, Tailwind CSS v4 (theme mapped to the CSS variables
above) and shadcn/ui components copied into `web/src/components/ui/` (Button, and Badge as Stamp); the FAQ
uses native `<details>`. Pre-rendered at build time with `react-dom/server` into
`dist/index.html`. React is not shipped to the browser: `src/enhance.ts` adds only the theme
toggle and copy buttons, so the page reads fine without JavaScript (R3.1).

**Layout** (mobile first, one column below 768 px, two columns for the hero above it):

```text
┌──────────────────────────────────────────┐
│ SwadeshPay                     [Theme]   │
├──────────────────────────────────────────┤
│ Pay with a QR, even with no              │  ┌────────────┐
│ mobile data.                             │  │ phone frame│  live HTML
│ Scan, check, then pay through *99#       │  │ showing the│  render of the
│ or your UPI app.                         │  │ Review     │  real Review
│ [ Download for Android ]  Test Build     │  │ screen     │  screen
│ iPhone: coming later                     │  └────────────┘
├──────────────────────────────────────────┤
│ Works with no mobile data   (2 columns)  │
│ 1 Scan  2 Check  3 Pay      (ledger rows)│
│ Safety  ·  Made for everyone             │
│ Download (version, size, SHA-256 [Copy]) │
│ Questions (accordion)                    │
│ Footer: Independent app. Not affiliated… │
└──────────────────────────────────────────┘
```

The hero phone shows real UI built from the same tokens, not a screenshot, so it stays sharp,
themes with the page, and is readable by screen readers. A short product video (Remotion,
rendered at build time) may replace it later, once the Remotion license is confirmed.

**Download data.** `pages.yml` reads the latest GitHub Release and writes
`web/src/generated/release.json` before the build. If there is no release yet, the section says
"No Android build published yet."

## 4. Android app

**Stack.** Kotlin 2.x, Jetpack Compose (BOM), Material 3 with a fully custom colour scheme and
type scale from tokens, Navigation Compose, and CameraX for the camera. QR decoding stays on
ZXing core, which runs fully on the phone; a cloud-linked barcode SDK is not used.
`minSdk 29`, `targetSdk 36`.

**Modules.** One app module, packages:

```text
dev.g4stein.swadeshpay
  core/        Payment.kt (port of Payment.java, same shared vectors), Guards.kt, Links.kt
  data/        SharedPreferences-backed stores (payees, history, prefs)
  scan/        CameraX analyser + ZXing, crop to guide box
  ui/theme/    Tokens.kt (generated), Theme.kt, Type.kt
  ui/components/ Stamp, LedgerCard, BigButton, AmountField, UpiIdText, WarningBlock
  ui/screens/  Home, Scan, Manual, Review, Handoff, UssdSheet, ReturnCheck, History, Settings, About
  entry/       ScanTileService, ScanWidget, shortcuts.xml
```

**Accessibility building blocks.**
- `UpiIdText`: wraps, never ellipsises, exposes "Spell out" as a TalkBack custom action.
- `ReadAloud`: Android `TextToSpeech`, checks for an installed on-device voice first, speaks
  "Pay ram dot kirana at okaxis, one hundred fifty rupees".
- `Haptics`: `View.performHapticFeedback` patterns (1, 2, 3 pulses), so no VIBRATE permission.
- All screens tested at font scale 2.0 in Compose previews and screenshot tests.

**Permissions and contract checker.** The app still requests only CAMERA. `check_contract.py`
is updated for the new components:
- `ScanTileService` must be the only exported service and must require
  `android.permission.BIND_QUICK_SETTINGS_TILE`.
- `ScanWidget` must be the only exported receiver and must only accept
  `android.appwidget.action.APPWIDGET_UPDATE`.
- The existing rules stay: no direct call or USSD APIs, one `ACTION_DIAL` with fixed `*99#`,
  local-only image picker, no backup, no cleartext.

**Migration.** The Java screens are replaced screen by screen. `Payment.java` is kept until
`Payment.kt` passes every shared vector, then removed in the same PR. Saved payees and history
keep the same storage keys, so updating the app keeps the user's data.

## 5. CI and release

- `android.yml`: unit tests (shared vectors included), lint, Compose screenshot tests, APK build,
  contract check, `build_tokens.py --check`.
- `web.yml`: typecheck, lint, build with `VITE_BASE=/offline-upi-helper/`, asset base-path check,
  JS size budget, `build_tokens.py --check`.
- `release.yml` on `v*` tags: checks the tag matches `versionName` and `versionCode` is higher than
  the previous tag's, then publishes the Test Build APK + `.sha256` to GitHub Releases and starts
  `pages.yml`.
- `pages.yml`: writes `release.json`, builds, deploys to GitHub Pages.
- All third-party actions pinned by commit SHA; least-privilege permissions.

## 6. Open item

- **Remotion license:** free for individuals and companies with up to 3 employees. Needs the
  user's confirmation before a product video is added.
