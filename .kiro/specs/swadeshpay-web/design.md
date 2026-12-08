# Design: SwadeshPay Web

Requirements: [requirements.md](requirements.md). Requirement numbers are written as R4.5 etc.

## 1. Overview

A static single-page app in `web/`, built by Vite, served by GitHub Pages, cached by a service
worker. All logic runs in the browser. Most decisions copy the Android app, so the two behave
the same: the parser, the ₹5,000 cap, the retry guard and the saved-payee label rule.

```mermaid
flowchart LR
  subgraph Browser
    UI[Preact screens] --> Core[core/: parser, amount, guards, links]
    UI --> Scan[scan/: camera + decoder]
    UI --> Store[(IndexedDB: payees, history, prefs)]
    SW[Service worker] -. precache .- Assets[(HTML, JS, CSS, fonts, icons, wasm)]
  end
  Core -->|upi://pay or app scheme| UPIApp[User's UPI app]
  Core -->|tel:*99%23| Dialer[Phone dialer]
  Core -->|clipboard write| Clip[Clipboard]
  Pages[GitHub Pages /offline-upi-helper/] --> SW
  Releases[GitHub Releases APK] -.link.- UI
```

There is no backend. The only network traffic is the browser fetching the app's own files.

## 2. Repository layout

```text
testdata/
  upi-qr-vectors.json          # shared by Android + web (R3)
web/
  index.html                   # CSP meta, root element, no inline script
  vite.config.ts               # base from VITE_BASE (default '/'), vite-plugin-pwa
  package.json, tsconfig.json, eslint.config.js
  public/
    fonts/                     # IBM Plex Sans, Plex Sans Devanagari, Plex Mono (woff2 subsets)
    icons/                     # app icons 192/512/maskable, favicon.svg
  src/
    main.tsx, app.tsx          # bootstrap, hash router, frame check (R1.5)
    core/
      upi.ts                   # parse(), manual(), validatedAmount(); port of Payment.java
      amount.ts                # paise maths and en-IN formatting
      guards.ts                # retry guard, first-time payee, look-alike, scam words
      links.ts                 # upi:// builder, iOS app schemes, tel link
      platform.ts              # android / ios / desktop, in-app browser, standalone
    scan/
      camera.ts                # getUserMedia, torch, track cleanup
      detector.ts              # native BarcodeDetector or lazy wasm ponyfill
      crop.ts                  # guide box → video pixel rectangle
    store/
      db.ts                    # ~60-line IndexedDB wrapper, no dependency
      payees.ts, history.ts, prefs.ts
    i18n/
      en.json, hi.json, t.ts   # build fails on missing hi keys (R12.2)
    ui/
      tokens.css, base.css     # design tokens, reset, typography
      Button.tsx, Field.tsx, Card.tsx, Banner.tsx, Sheet.tsx, Icon.tsx, Toast.tsx
    screens/
      Home.tsx, Scan.tsx, Manual.tsx, Review.tsx, Handoff.tsx, ReturnCheck.tsx,
      History.tsx, Payees.tsx, Download.tsx, Help.tsx, Privacy.tsx, Settings.tsx
    generated/release.json     # written by CI from the latest GitHub Release (R9.3)
  test/                        # Vitest: core + vectors + a few screen tests
.github/workflows/
  android.yml                  # existing, plus shared-vector test
  web.yml                      # type-check, lint, test, build on push/PR
  pages.yml                    # reusable + on push to main: build and deploy Pages
  release.yml                  # on tag v*: APK + sha256 → Release, then calls pages.yml
```

### Dependencies (kept small)

| Package | Why | Loaded |
| --- | --- | --- |
| `preact` | UI, about 4 KB gzip | Always |
| `barcode-detector` (ponyfill, ZXing-C++ wasm) | QR decoding where `BarcodeDetector` is missing (iOS Safari, Firefox) | Only when needed (R2.5) |
| `vite`, `vite-plugin-pwa`, `typescript`, `vitest`, `eslint` + `typescript-eslint` | Build and checks | Dev only |

The `barcode-detector` package fetches its `.wasm` from jsDelivr by default. We call
`prepareZXingModule({ overrides: { locateFile } })` so it loads the copy bundled in our build
instead ([barcode-detector README](https://github.com/Sec-ant/barcode-detector)). The service
worker precaches the wasm (about 1 MB) so scanning works offline on iOS too.

## 3. Routing, base path and service worker

- **Hash routes** (`#/`, `#/scan`, `#/review`, `#/history`, …). GitHub Pages returns 404 for
  unknown paths, and hash routes avoid that and any navigation-fallback rules.
- **Configurable base (R15.4).** `vite.config.ts` reads `VITE_BASE`, normalises it to start and
  end with `/`, and defaults to `/`:

  ```ts
  const base = normaliseBase(process.env.VITE_BASE ?? '/'); // '/offline-upi-helper/' on Pages
  export default defineConfig({ base, plugins: [preact(), VitePWA({ /* scope: base, ... */ })] });
  ```

  `pages.yml` sets `VITE_BASE=/offline-upi-helper/`. Local `npm run dev` and `npm run preview`
  use `/`. CI also builds once with the Pages value so path bugs show up in PRs.
- App code never hard-codes the path. It uses relative imports and `import.meta.env.BASE_URL`
  (for example for the wasm `locateFile` and the manifest icons).
- `vite-plugin-pwa` in `generateSW` mode with `registerType: 'prompt'`. The manifest sets `id`,
  `scope` and `start_url` to `base`, `display: standalone`, theme `#173F2B`, background `#F3F6F0`.
- Precache: all built JS, CSS, HTML, fonts, icons and the wasm. Nothing is cached at runtime,
  because no other origin is ever fetched.
- Updates (R1.3): `onNeedRefresh` sets a flag. The banner shows on Home, History or Help only,
  and calls `updateSW(true)` when tapped.
- CI check: after the Pages-value build, a script fails if any emitted root-relative URL in
  `dist/` does not start with `$VITE_BASE`, or if any `http(s)://` URL other than GitHub
  Releases/repo links appears.

## 4. Core modules

### 4.1 `core/upi.ts`, a port of `Payment.java` (R3)

```ts
export interface Payment {
  vpa: string; name: string; note: string; reference: string;
  amount: string;        // "" or normalised "123.45"
  dynamic: boolean;      // checkout QR
  signed: boolean;       // has `sign`; never modify (R5.2)
  raw: string | null;    // trimmed QR text, or null for manual entry
}
export function parse(payload: string): Payment;            // throws UpiError
export function manual(vpa: string, label: string, amount: string): Payment;
export function validatedAmount(input: string): string;    // throws UpiError
```

How each Java rule maps to the browser:

| Java | Web |
| --- | --- |
| `Character.getType` in Cc, Cf, Cs, Zl, Zp | `/[\p{Cc}\p{Cf}\p{Cs}\p{Zl}\p{Zp}]/u` (also catches lone surrogates) |
| UTF-8 decoder with `REPORT` | `new TextDecoder('utf-8', { fatal: true })`, which also rejects overlong and surrogate bytes |
| `BigDecimal` limit check | Convert to integer paise (at most 9 digits, safe in a JS number) |
| Error messages | `UpiError.code` plus i18n key, so messages can be translated |

`testdata/upi-qr-vectors.json`:

```json
{
  "version": 1,
  "parse": [
    { "id": "printed-raw-space", "input": "upi://pay?pa=shop@okaxis&pn=Ram Kirana",
      "ok": true, "vpa": "shop@okaxis", "name": "Ram Kirana", "amount": "", "dynamic": false },
    { "id": "duplicate-case-key", "input": "upi://pay?pa=shop%40bank&PA=evil@bank", "ok": false }
  ],
  "amount": [ { "input": "1.2", "ok": true, "value": "1.20" }, { "input": "5000.01", "ok": false } ]
}
```

Android reads the file in a new `SharedVectorsTest.java`. Gradle passes the path with
`testOptions.unitTests.all { systemProperty 'upiVectors', rootProject.file('testdata/upi-qr-vectors.json').path }`.
Unit tests need `testImplementation 'org.json:json:<current>'`, because `android.jar` only has
stub `org.json` classes on the JVM. Error messages are not compared, only accept or reject plus
the fields, because the two apps word errors differently.

### 4.2 `core/guards.ts` (R4.4–R4.7)

- `isFirstTime(vpa)`: no saved payee and no history record with that VPA (case-insensitive).
- `lookAlike(vpa, saved)`: returns the saved payee when the edit distance between the lowercased
  VPAs is 1, or when the part before `@` matches and the handle differs. It skips exact matches.
- `scamHint(note)`: case-insensitive whole-word match against a short English and Hindi list in
  `i18n`. It only triggers a reminder and never blocks.
- `recentHandoff(vpa, amount, now)`: same result as Android `recentHandoff` +
  `HandoffRecency.mayStillBeRecent`, which treats an unknown or future time as recent.

**Safari storage caveat.** Safari can delete storage for a website after 7 days without use,
unless the site was added to the Home Screen. Help and Settings say so, the app calls
`navigator.storage.persist()` after the first save, and the retry guard is described as a helper
rather than a guarantee.

### 4.3 `core/links.ts` (R5, R6)

```ts
export function upiAppLink(p: Payment, typedAmount: string): string
export function iosAppLinks(p: Payment, typedAmount: string): { app: IosApp; href: string }[]
export const DIAL_HREF = 'tel:*99%23';
```

`upiAppLink` follows these rules:
1. From a QR (`raw` is not null): start from `raw` unchanged.
   - If `signed`, or the QR already has an amount, return it unchanged.
   - Else if `typedAmount` is set, append `&am=<value>` and `&cu=INR` if `cu` is missing.
2. Manual entry: `upi://pay?pa=<enc vpa>&pn=<enc label or vpa>&cu=INR` plus `&am=` if set,
   built with `encodeURIComponent`.

On iOS, each UPI app has its own URL scheme and there is no system chooser
([Cashfree UPI Intent docs](https://www.cashfree.com/docs/payments/manage/payment-methods/upi-intent)).
The table below lists schemes to **test on a real iPhone** (task 9.3). Only schemes marked
confirmed are shown to users (R5.6).

| App | Scheme to try (query = the `upi://pay?` query) | Status |
| --- | --- | --- |
| PhonePe | `phonepe://pay?<query>` | Unconfirmed |
| Paytm | `paytmmp://pay?<query>` | Unconfirmed |
| Google Pay | `gpay://upi/pay?<query>`, then `tez://upi/pay?<query>` | Unconfirmed |
| BHIM | to be found during the device test | Unconfirmed |

Every row starts hidden. A button is switched on in code only after the device test in task 9.3
confirms its scheme on a real iPhone and the result is recorded in `docs/FIELD_TEST.md`. Until
then, iOS users see Copy UPI ID as the primary online action, plus manual steps.

Safari shows an "address is invalid" alert if the app is not installed, and a web page cannot
check this beforehand. So the buttons read "Open PhonePe (if installed)", and Copy UPI ID stays
the primary action on iOS.

iPhone does not dial links containing `*` or `#`
([Apple Phone Links](https://developer.apple.com/library/archive/featuredarticles/iPhoneURLScheme_Reference/PhoneLinks/PhoneLinks.html)).
So on iOS, the `*99#` route shows the code for typing by hand (R6.2).

**No-app detection (R5.5).** On tap, start a 1,500 ms timer and cancel it on
`visibilitychange` to hidden or on `pagehide`. If the timer fires, the page is still in front,
so show the fallback panel.

### 4.4 `core/platform.ts`

- `os`: `android` | `ios` | `other`. iPadOS counts as `ios` when `navigator.maxTouchPoints > 1`
  on a "Macintosh" user agent.
- `inAppBrowser`: user-agent markers such as `FBAN`, `FBAV`, `Instagram`, `WhatsApp`, `Line/`,
  `; wv)`. This is a heuristic and only shows a hint (R5.8).
- `standalone`: `matchMedia('(display-mode: standalone)')` or `navigator.standalone`.

## 5. Scanner (R2)

1. On tap: `getUserMedia({ video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 } }, audio: false })`.
2. Detector: if `'BarcodeDetector' in window` and `getSupportedFormats()` includes `qr_code`,
   use it. Otherwise use `import('barcode-detector/ponyfill')` and its `prepareZXingModule`.
3. Loop: `requestVideoFrameCallback` (fallback `requestAnimationFrame`), at most about
   7 decodes per second, like Android's 135 ms throttle. Each frame is drawn to an
   `OffscreenCanvas` cropped to the guide box (`scan/crop.ts` maps the CSS box to video pixels,
   allowing for `object-fit: cover`), and `detect()` runs on that canvas.
4. Torch: if `track.getCapabilities().torch` exists, show the toggle and use
   `applyConstraints({ advanced: [{ torch }] })`.
5. On a result: stop all tracks, vibrate 30 ms if allowed, announce "QR found", then go to
   Review. On `visibilitychange` hidden or leaving the route: stop all tracks.
6. Upload QR image: `<input type="file" accept="image/*">`, then `createImageBitmap`, downscale
   to at most 2 MP (same as Android), and detect on the whole image. The image is never stored.

## 6. Storage (R8)

IndexedDB database `swadeshpay`, version 1:

| Store | Key | Value |
| --- | --- | --- |
| `payees` | `vpa` (lowercased) | `{ vpa, label, labelSource: 'user', savedAt }`, max 30 |
| `history` | `id` (uuid) | `{ id, vpa, amount, route: 'app' \| 'ussd' \| 'copy', when, status: 'pending' \| 'paid' \| 'not_paid' \| 'unsure' }`, max 50 |
| `prefs` | key | language, theme, onboarding flags |

The spending summary (R8.5) is computed when the screen opens. It counts records marked `paid`,
grouped by calendar month and by VPA.

## 7. Screens and flow

```mermaid
flowchart TD
  Home -->|Scan QR| Scan --> Review
  Home -->|Upload image / Paste text| Review
  Home -->|Enter UPI ID| Manual --> Review
  Home -->|Saved payee chip| Review
  Review -->|Continue| Handoff
  Handoff -->|Pay in UPI app| ReturnCheck
  Handoff -->|Dial *99#| ReturnCheck
  Handoff -->|Copy UPI ID| ReturnCheck
  ReturnCheck --> History
```

**Home.** Top bar: the "SwadeshPay" wordmark, and a menu holding Language, Theme, History,
Saved payees, Download Android app, Help and Privacy. Below it is a status line, either
"No data · *99# still works with signal" or "Online". Up to 4 saved payees appear as large
tiles with the UPI ID and the user's label, which gives quick repeat payments like Google Pay's
people grid but stored only on this device. The bottom area is reachable by thumb: a full-width
**Scan QR** button, with **Upload image** and **Enter UPI ID** below it.

**Review.** A card shows the UPI ID (Plex Mono, 22 px, "Unverified" tag) and the QR label
underneath. Next comes the amount field or read-only amount, then at most one full-size banner,
chosen in this order: look-alike, retry guard, checkout QR, scam hint, first-time. Any other
warnings follow as short lines. The **Continue** button is fixed at the bottom.

**Handoff.** A bottom sheet with the three routes in signal-aware order (R7). Each route is a
row with an icon, the action name and one line of help. The `*99#` route opens the cheat sheet:
the UPI ID in groups of four (`ramk irana @oka xis`) with Copy, then the amount, the menu steps,
and **Dial *99#**.

**ReturnCheck.** When the page becomes visible after a handoff, it asks "What did your UPI app or
bank show?" with Paid, Not paid and Not sure. It never says "Payment successful".

**Download.** Shows the "Test Build (Debug Signed)" tag, version, date, size, SHA-256 (with
Copy), the check command `sha256sum SwadeshPay-test-debug.apk`, 3 install steps, and a note that
this is not a Play Store build and that updates may need an uninstall first. On iOS and desktop,
the button is replaced by "This file is for Android phones".

## 8. Visual design system (R10)

**Colour tokens** (light from Android `MainActivity`, dark derived from the same hues and checked
for 4.5:1 contrast):

| Token | Light | Dark |
| --- | --- | --- |
| `--bg` | `#F3F6F0` | `#0F1A14` |
| `--surface` | `#FFFFFF` | `#16241C` |
| `--ink` | `#172920` | `#E6EFE7` |
| `--muted` | `#48594D` | `#A9BAAE` |
| `--line` | `#D2DED1` | `#2A3B31` |
| `--primary` | `#173F2B` | `#DAF2A9` |
| `--on-primary` | `#FFFFFF` | `#10261A` |
| `--accent` | `#DAF2A9` | `#2E5A3F` |
| `--warn-ink` / `--warn-bg` | `#69441E` / `#FAECD4` | `#F4D3A6` / `#3A2A16` |

**Type.**
- Families: IBM Plex Sans, IBM Plex Sans Devanagari for Hindi, and IBM Plex Mono for UPI IDs.
  These form one design family across both scripts, are SIL OFL licensed, and are self-hosted
  as woff2 subsets.
- Amounts use `font-variant-numeric: tabular-nums`.
- Scale: 13 / 15 / 17 / 22 / 30 px, line-height 1.4 (1.6 for Devanagari).

**Shape and space.**
- Spacing on a 4 px grid: 8, 12, 16, 24, 32.
- Corner radius: 14 px for buttons and fields, 20 px for cards.
- Elevation comes from a 1 px `--line` border, not shadows.

**Icons.** About 12 hand-drawn inline SVGs on a 24 px grid with 1.75 px strokes: scan, image,
keyboard, copy, phone, app, history, star, shield, info, torch, close.

**Motion.** 150–200 ms ease-out for sheet slide and press feedback. Turned off under
`prefers-reduced-motion`. The 30 ms haptic on QR found is the only "celebration".

**Things we will not do** (R10.5): gradient hero, blobs, glass, emoji icons, illustrations,
carousels, confetti, "Revolutionise payments" copy, fake numbers or testimonials.

## 9. Accessibility and languages (R11, R12)

- Semantic HTML: buttons are `<button>`, routes are `<a>`, each screen has one `<h1>`.
- After each route change, focus moves to that `<h1>`. The sheet traps focus and closes on Escape.
- Live regions announce scanner status and copy confirmation ("UPI ID copied").
- The "Spell out" control reads the UPI ID letter by letter, using text with
  `aria-label="r a m dot k i r a n a at o k a x i s"`.
- `t(key, vars)` looks up `en.json`/`hi.json`. A build script compares the key sets and fails
  if any are missing.
- **English only at launch (R12.1–R12.4).** The active language is resolved once at startup:
  1. `?lang=hi` in the URL turns on Hindi preview for this visit only. It isn't saved to `prefs`.
  2. A build with `VITE_ENABLE_HINDI=true` shows the switcher in Settings.
  3. Otherwise the language is English and no switcher is rendered.

  Preview mode adds a small "Hindi preview, not reviewed" tag in the top bar. Turning Hindi on
  for everyone means flipping the build flag in `pages.yml`, in a PR that records the reviewer.
- `document.documentElement.lang` follows the active language.

## 10. Security (R13)

`index.html` meta CSP:

```text
default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self';
img-src 'self' blob: data:; font-src 'self'; connect-src 'self'; media-src 'self' blob:;
worker-src 'self'; manifest-src 'self'; object-src 'none'; base-uri 'none'; form-action 'none'
```

- Preact sets styles through the DOM (CSSOM), which `style-src 'self'` allows. There are no
  inline `<style>` or `<script>` tags.
- Frame check (R1.5): if `window.top !== window.self`, render only a link that opens the app at
  the top level.
- Clipboard: `navigator.clipboard.writeText` only from a click handler. It has a fallback to a
  selected read-only field with "Press and hold to copy" if the call fails.
- No `innerHTML`. All QR text is rendered as text nodes.

## 11. CI, release and deployment (R9, R15)

**`web.yml`** runs on push and PR, for changes under `web/**` or `testdata/**`:
`npm ci`, `npm run typecheck`, `npm run lint`, `npm test`, `npm run build`, then the asset path
check.

**`android.yml`** also runs `SharedVectorsTest`. Its path filter adds `testdata/**`.

**`release.yml`** runs on tags `v*`, with `permissions: contents: write`:
1. Check that the tag matches `versionName` in `app/build.gradle`.
2. If all four signing secrets exist, run `assembleRelease` with the signing config and use the
   label "Release". Otherwise run `assembleDebug` and use the label "Test Build (Debug Signed)".
3. Copy the APK to `SwadeshPay-test-debug.apk` (or `SwadeshPay-<version>.apk` for Release) and
   write `<file>.sha256` with `sha256sum`.
4. Run the existing `check_contract.py --apk` on that file.
5. `gh release create "$TAG" <apk> <sha256> --title "SwadeshPay $TAG — <label>" --notes-file ...`,
   marked `--prerelease` while it is a test build.
6. Call `pages.yml` as a reusable workflow (`uses: ./.github/workflows/pages.yml`). Events
   created with `GITHUB_TOKEN` do not start other workflows, so the deploy must be called
   directly.

**`pages.yml`** runs on push to `main`, `workflow_call` and `workflow_dispatch`, with
`permissions: contents: read, pages: write, id-token: write`:
1. Read the latest release with `gh api repos/{owner}/{repo}/releases/latest` and its `.sha256`
   asset, then write `web/src/generated/release.json`
   (`{ tag, date, sizeBytes, sha256, label, assetName }`). If there is no release yet, write
   `null` and the page says "No Android build published yet".
2. `npm ci && VITE_BASE=/offline-upi-helper/ npm run build`, then the asset path check, then
   `actions/upload-pages-artifact` and `actions/deploy-pages`. `VITE_ENABLE_HINDI` is not set
   until the Hindi review is done.

One-time owner step: Settings → Pages → Source: GitHub Actions.

GitHub Pages is the only production host. Vercel may be pointed at `web/` (build `npm run build`, output `dist`, `VITE_BASE` unset) as a temporary preview to check the frontend; it is not a supported host and nothing in the repo depends on it.

**Signing guide in `docs/RELEASE.md`:**
- `keytool -genkeypair -v -keystore swadeshpay-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias swadeshpay`,
  run outside the repo.
- Store the keystore as base64 in `SWADESHPAY_KEYSTORE_BASE64`, plus `SWADESHPAY_KEYSTORE_PASSWORD`,
  `SWADESHPAY_KEY_ALIAS` and `SWADESHPAY_KEY_PASSWORD`.
- Keep two offline backups. Losing the key means users must uninstall to update.
- Note that a Play release would use Play App Signing.
- `app/build.gradle` gets a `release` signing config that reads these values from environment
  variables only when all four are present.

## 12. Errors and edge cases

| Situation | Behaviour |
| --- | --- |
| Unsupported or invalid QR | One-line reason (translated `UpiError` code), plus "Enter UPI ID instead" |
| QR or typed amount over ₹5,000 | Rejected on every route, same as Android (R4.9). Message: "SwadeshPay supports payments up to ₹5,000. For larger amounts, open your UPI app directly." |
| Camera busy or blocked by OS | "Camera is in use by another app" with Upload/Enter options |
| Wasm fails to load (corrupt cache) | Scanner disabled with a message. Upload, paste and manual entry still work. "Reload app" in Settings |
| `clipboard.writeText` rejected | Show the ID in a selected field to copy by hand |
| UPI app did not open | Fallback panel after 1.5 s (R5.5) |
| In-app browser | Hint to open in Chrome/Safari, with a Copy link button |
| Storage full or blocked (private mode) | App works. History/payees show "Can't save in this browser mode" |
| No release published | Download page says so, with a link to the Releases page |

## 13. Testing strategy

- **Vitest (core):** parser against `testdata/upi-qr-vectors.json`, amount maths and formatting,
  guards (look-alike, retry window boundaries same as `HandoffRecencyTest`, scam words), link
  builder (signed QR untouched, amount append rules, manual encoding), platform detection with
  fixed user-agent strings, crop mapping.
- **Vitest + `@testing-library/preact` (a few):** Review shows the right single banner. Handoff
  order flips with online/offline. ReturnCheck never shows a success phrase.
- **Build checks:** i18n key parity, asset base-path scan, bundle size budget (R14.1).
- **Manual device matrix**, added to `docs/FIELD_TEST.md`: Android Chrome, Samsung Internet,
  iOS Safari, WhatsApp/Instagram in-app browsers. Each run checks offline reload, scan, torch,
  `upi://` with a merchant QR and with a personal VPA, `tel:*99%23`, the iOS app schemes and
  install to home screen. No real payment is needed except an optional ₹1 merchant test by the
  account holder.
- Optional (marked `*` in tasks): Playwright smoke test, Lighthouse CI budget.

## 14. Decisions (resolved with the user)

1. **₹5,000 cap:** applies to every route in v1, for full parser parity, with the notice in
   R4.9. In v1.1 the limit may move to the `*99#` route layer, which needs a matching change in
   `Payment.java`, the web parser and the shared vectors.
2. **Hindi:** English only at launch. `hi.json` stays complete in the repo, reachable through
   `?lang=hi` or `VITE_ENABLE_HINDI=true` until a native speaker reviews it.
3. **iOS app buttons, BHIM included:** all hidden until confirmed on a real iPhone. Copy UPI ID
   is the primary online action on iOS.
4. **Base path:** `VITE_BASE`, `/` by default, `/offline-upi-helper/` in the Pages workflow.
