# Requirements: SwadeshPay Web

## Introduction

SwadeshPay Web is an offline-first, installable web app (PWA) served from GitHub Pages at
`https://g4stein.github.io/offline-upi-helper/`. It does the same job as the Android helper:
read a UPI QR, review the details with safety checks, then hand the payment to something that
can actually move money. It adds one route the Android app does not have: when the phone is
online, it can open the user's own UPI app (Google Pay, PhonePe, Paytm, BHIM and others).

SwadeshPay never moves money. It has no server, account, bank linking, balance check, collect
request, receipt or PIN entry. "Better than Google Pay" means better at the moments Google Pay
handles badly: no data, weak signal, unclear QRs, scam QRs and double payments after a timeout.

The website also hosts the **Download Android APK** button, pointing to GitHub Releases.

### Decisions already made (from the user)

- Stack: Vite + TypeScript + Preact, plain CSS with design tokens, offline-first.
- Location: `web/` in this repo. Android and web run the same JSON parser test vectors.
- Hosting: GitHub Pages under the `/offline-upi-helper/` base path, no custom domain yet. The
  base path is a build variable (`VITE_BASE`), `/` by default for local dev and previews.
- ₹5,000 limit on every route in v1, with a clear notice pointing larger payments to the
  user's UPI app.
- English only at launch. Hindi stays in the repo behind a preview flag until a native speaker
  reviews it.
- iOS: every app-launch button (PhonePe, Google Pay, Paytm, BHIM) stays hidden until confirmed
  on a real iPhone. Copy UPI ID is the primary online action there.
- APK: published on GitHub Releases, labelled **"Test Build (Debug Signed)"** until release
  signing secrets exist, with its SHA-256 shown. `docs/RELEASE.md` gets a signing guide.
- Online handoff is allowed, with a **Copy UPI ID** fallback always shown next to it, and no
  reliance on generic `upi://` links on iOS.
- Name: SwadeshPay everywhere. The Android package becomes `dev.g4stein.swadeshpay` (separate PR).
- The Android app stays offline. At most it gets a plain text link to the website in Help.

## Glossary

| Term | Meaning |
| --- | --- |
| UPI ID (VPA) | Payee address such as `name@bank`. Never verified by SwadeshPay. |
| QR label | The `pn` name inside a QR. Chosen by whoever printed the QR, so it is untrusted. |
| Static QR | A QR without order fields. The payer usually types the amount. |
| Checkout QR | A QR with `tr`, `tid`, `sign`, `mc`, `mam`, `orgid`, `url` or `invoice`. Same rule as `Payment.java`. |
| Signed QR | A QR with a `sign` field. It must be forwarded byte-for-byte or not at all. |
| Handoff | Passing details to a UPI app, the phone dialer (`*99#`), or the clipboard. A handoff is not a payment. |
| Route | One of: **UPI app** (online), **`*99#`** (cellular, no data), **Copy** (manual paste anywhere). |
| Test Build | A debug-signed APK from CI, labelled "Test Build (Debug Signed)". |
| Base path | URL prefix the app is served from, set by the `VITE_BASE` build variable: `/offline-upi-helper/` on GitHub Pages, `/` for local dev and other preview hosts. |

## Requirements

### Requirement 1: Offline-first installable app

**User story:** As someone in a shop with no mobile data, I want SwadeshPay to open and work
without a connection, so I can still prepare a payment.

1. WHEN the site has been loaded once, THE app SHALL open and run scanning, review, `*99#`
   guidance, Copy, history and saved payees with no network connection.
2. THE service worker, web manifest `scope`/`start_url`, icons, fonts and all asset URLs SHALL
   resolve under the configured base path, and nothing SHALL be requested outside it. On GitHub
   Pages the base path is `/offline-upi-helper/`.
3. WHEN a new version has been downloaded in the background, THE app SHALL show a small
   "Update ready" banner and SHALL NOT reload by itself while the user is on Review or Handoff.
4. THE app SHALL offer installation only after the user has completed one review, never on
   first load. On iOS it SHALL show short "Add to Home Screen" steps instead of a prompt.
5. IF the page is opened inside a frame, THEN THE app SHALL show only a "Open SwadeshPay
   directly" link and no payment controls (GitHub Pages cannot send `frame-ancestors`).

### Requirement 2: Getting a payee in

**User story:** As a payer, I want to scan, import or type the payee quickly, so I spend
seconds on this, not minutes.

1. THE home screen SHALL show **Scan QR** as the single primary action, reachable by thumb at
   the bottom of the screen, with **Upload QR image** and **Enter UPI ID** as secondary actions.
2. THE app SHALL request the camera only after the user taps Scan, and SHALL use the rear camera.
3. WHILE scanning, THE app SHALL decode only the area inside the visible guide box, so a nearby
   QR outside the box is not picked up (same rule as the Android scanner).
4. WHERE the camera exposes a torch, THE scanner SHALL show a torch toggle.
5. WHEN the browser supports `BarcodeDetector` with `qr_code`, THE app SHALL use it. OTHERWISE
   it SHALL use a bundled ZXing WebAssembly decoder served from the app's own origin, never a CDN.
6. WHEN the user leaves the scanner, the tab is hidden, or a QR is found, THE app SHALL stop
   every camera track.
7. THE app SHALL NOT store, upload or log camera frames, imported images or decoded text,
   except the parsed details the user chooses to save.
8. IF camera permission is denied or no camera exists, THEN THE app SHALL explain this in one
   sentence and offer Upload QR image and Enter UPI ID.
9. THE app SHALL let the user paste QR text into a text box. It SHALL NOT read the clipboard
   by itself.

### Requirement 3: One parser, shared with Android

**User story:** As the maintainer, I want the web and Android apps to accept and reject exactly
the same QRs, so users get the same answer on both.

1. THE web parser SHALL implement the same rules as `Payment.java`: `upi://pay?` prefix
   (case-insensitive), no fragment, no duplicate or case-aliased keys, strict percent-encoding
   and UTF-8, hidden/bidi/control characters rejected, VPA pattern, ₹0.01 to ₹5,000 with up to
   two decimals, INR only, empty or zero `am` meaning "payer enters amount", and the same
   checkout-field list.
2. THE repo SHALL contain `testdata/upi-qr-vectors.json` with accepted and rejected inputs and
   their expected results, covering at least every case in the current `PaymentTest.java`.
3. THE Android unit tests and the web unit tests SHALL both run every vector, and CI SHALL fail
   if either suite disagrees with the file.
4. WHEN a parser rule changes, THE change SHALL update the vectors, `Payment.java` and the web
   parser in the same PR.

### Requirement 4: Review with safety checks

**User story:** As a payer, I want the review screen to catch the mistakes and scams that cost
people money, without making me read a wall of warnings.

1. THE review screen SHALL show the UPI ID as the largest text, left-to-right, with an
   "Unverified" tag, and the QR label in smaller text marked "Name in QR (not verified)".
2. WHEN the QR contains an amount, THE amount SHALL be shown read-only. OTHERWISE THE app SHALL
   show an amount field with a numeric keypad, Indian digit grouping (₹1,250.00) and inline errors.
3. WHEN the QR is a checkout QR, THE app SHALL explain that `*99#` and Copy cannot close the
   merchant's order, and SHALL require the user to confirm before those routes. The UPI app
   route SHALL NOT need that confirmation, because it forwards the original QR.
4. WHEN the UPI ID has never been used or saved on this device, THE app SHALL show a
   "First time paying this UPI ID" note.
5. WHEN the UPI ID differs from a saved payee by one character, or has the same name part with a
   different handle (`ram@okaxis` vs `ram@okicici`), THE app SHALL warn "Looks like your saved
   payee <x>, but it's different" and show both side by side.
6. WHEN the QR note contains common scam words (receive, refund, cashback, prize, lottery, KYC,
   reward, and Hindi equivalents), THE app SHALL show: "You never need to pay or enter a PIN to
   receive money."
7. WHEN a handoff for the same UPI ID and amount is still pending from the last 24 hours, THE
   app SHALL block a new handoff until the user opens History or confirms it is a new payment
   (same rule as Android `HandoffRecency`).
8. THE review screen SHALL show at most one warning banner at full size at a time. Further
   warnings SHALL be listed as short lines below it.
9. IN v1, THE ₹5,000 limit SHALL apply to every route (UPI app, `*99#` and Copy), so the
   Android and web parsers accept exactly the same QRs. WHEN a QR amount or a typed amount is
   over ₹5,000, THE app SHALL say: "SwadeshPay supports payments up to ₹5,000. For larger
   amounts, open your UPI app directly." A later version may move the limit to the `*99#` route.

### Requirement 5: Online route, opening the user's UPI app

**User story:** As a payer with data, I want one tap to open my usual UPI app with the details
filled in, and a clear fallback when that doesn't work.

1. ON Android browsers, THE **Pay in UPI app** button SHALL open a `upi://pay?` link, letting
   Android show its own app chooser.
2. WHEN the details came from a QR, THE link SHALL forward the original QR text unchanged.
   WHEN the QR has no amount, no `sign` field, and the user entered an amount, THE app MAY
   append `am` (and `cu=INR` if missing). A signed QR SHALL never be modified.
3. WHEN the details were typed by hand, THE link SHALL be built only from validated fields:
   `pa`, `pn` (the user's label or the UPI ID), `am` if entered, and `cu=INR`.
4. THE app SHALL always show a 1-tap **Copy UPI ID** button next to Pay in UPI app, with the
   note: "Works best with shop QRs. For a personal UPI ID, your app may block links. Copy the
   ID and paste it in your app instead."
5. WHEN the page is still visible about 1.5 seconds after the tap, THE app SHALL assume no app
   opened and show the Copy and `*99#` options more prominently.
6. ON iOS, THE app SHALL NOT use a generic `upi://` link. **Copy UPI ID** SHALL be the primary
   online action. Per-app buttons (PhonePe, Google Pay, Paytm, BHIM) SHALL stay hidden until
   that app's scheme has been confirmed on a real iPhone and recorded in `docs/FIELD_TEST.md`.
   The same rule applies to every app, with no exceptions.
7. WHEN the user returns to SwadeshPay after a handoff, THE app SHALL ask "What did your UPI app
   show?" with: Paid, Not paid, Not sure. It SHALL record the answer locally as user-reported
   and SHALL NOT call it a payment confirmation.
8. WHERE the page is running in a known in-app browser (for example WhatsApp or Instagram), THE
   app SHALL suggest opening the page in Chrome or Safari, because those browsers often block
   app links.

### Requirement 6: `*99#` route, for cellular without data

**User story:** As a payer with signal but no data, I want everything I need on screen before I
dial, because I can't switch back easily during the USSD session.

1. ON Android, THE **Dial \*99#** button SHALL open `tel:*99%23`, which opens the dialer and
   never places the call by itself.
2. ON iOS, THE app SHALL explain that iPhone does not open codes with `*` or `#` from a link,
   and show `*99#` large, for the user to type in the Phone app.
3. BEFORE the dialer opens, THE app SHALL show a cheat sheet: the UPI ID split into groups of
   four characters in a monospace font with a Copy button, the amount, and the usual menu steps
   (Send Money → UPI ID → amount → check name → PIN), labelled "Menus differ by bank".
4. THE app SHALL state that `*99#` needs mobile signal and a bank-linked SIM, works without mobile
   data, and is limited to ₹5,000 per transfer by this app.
5. WHEN the dialer is opened, THE app SHALL record a pending handoff for the retry guard.

### Requirement 7: Signal-aware routing

**User story:** As a payer, I want SwadeshPay to put the route that will most likely work first,
without hiding the others.

1. THE app SHALL use `navigator.onLine` and `online`/`offline` events only as a hint.
2. WHILE the hint says online, THE handoff screen SHALL order: Pay in UPI app, Copy UPI ID,
   Dial `*99#`. WHILE it says offline, it SHALL order: Dial `*99#`, Copy UPI ID, Pay in UPI app
   (with "Needs mobile data").
3. ALL three routes SHALL stay reachable in both states.

### Requirement 8: Saved payees, history and a spending summary (local only)

**User story:** As a regular customer of a few shops, I want my payees one tap away and a rough
idea of what I spent, without giving my data to anyone.

1. THE app SHALL store saved payees and history only in this browser (IndexedDB).
2. WHEN saving a payee, THE app SHALL ask for the user's own label and SHALL NOT save the QR
   label (same rule as Android PR #3). The saved list SHALL lead with the UPI ID.
3. THE app SHALL keep at most 30 saved payees and 50 history records, oldest dropped first.
4. THE history screen SHALL show each handoff with route, amount, UPI ID, time and the
   user-reported status, and SHALL let the user change that status.
5. THE app SHALL show a monthly total and the top payees, counting only records the user marked
   Paid, labelled "Based on what you marked. Not a bank statement."
6. THE app SHALL offer **Delete all SwadeshPay data**, which clears IndexedDB, caches it owns and
   the service worker registration after confirmation, and SHALL warn that this also removes
   the retry guard.

### Requirement 9: Android APK download page

**User story:** As an Android user, I want to download the offline Android app from the site and
know exactly what I am installing.

1. THE site SHALL show a **Download Android APK** button linking to
   `https://github.com/g4stein/offline-upi-helper/releases/latest/download/SwadeshPay-test-debug.apk`.
2. WHILE no release signing secrets exist, THE button and release SHALL be labelled
   **"Test Build (Debug Signed)"**, with a note that each test build may need the previous one
   uninstalled first, because CI signs with a different debug key each time.
3. THE page SHALL show the version, release date, file size and full SHA-256 of the APK, read
   from the latest release when the site is built, plus a one-line check command.
4. THE page SHALL give short install steps (allow install from this browser, open the file) and
   state that this is not a Play Store build.
5. ON iOS and desktop, THE page SHALL say the APK is for Android phones and point to the web app.
6. THE release workflow SHALL publish `SwadeshPay-test-debug.apk` and
   `SwadeshPay-test-debug.apk.sha256` on every `v*` tag, then rebuild the site.
7. `docs/RELEASE.md` SHALL include a release-signing guide: creating the key outside the repo,
   the four GitHub Actions secret names, backup, and how the label switches to "Release" once
   those secrets exist.

### Requirement 10: Design quality

**User story:** As a user, I want an app that feels calm, quick and clearly made for this job,
not a generic template.

1. THE web app SHALL reuse the Android colour tokens (moss `#173F2B`, lime `#DAF2A9`, page
   `#F3F6F0`, ink `#172920`, muted `#48594D`, line `#D2DED1`, warning `#69441E` on `#FAECD4`)
   and add a dark theme from the same hues, following the system setting with a manual override.
2. THE app SHALL use self-hosted fonts only, with tabular figures for amounts and UPI IDs.
3. EVERY screen SHALL have one primary action. Touch targets SHALL be at least 48×48 CSS px.
4. Transitions SHALL be 200 ms or less and SHALL be turned off under `prefers-reduced-motion`.
5. THE UI SHALL NOT use decorative gradients, blurred blobs, glass effects, emoji as icons,
   stock illustrations, carousels, fake statistics, testimonials or marketing slogans.
6. Copy SHALL be short and plain. Buttons SHALL name the action ("Dial *99#", "Copy UPI ID"),
   never "Pay" alone and never "Payment successful".

### Requirement 11: Accessibility

1. THE app SHALL meet WCAG 2.2 AA, including 4.5:1 text contrast in both themes.
2. ALL controls SHALL be usable by keyboard and screen reader, with visible focus.
3. THE scanner SHALL announce "QR found" and errors through a live region.
4. Screen readers SHALL read the UPI ID character by character on request ("Spell out" button).

### Requirement 12: Languages

1. THE app SHALL ship **English only** by default. No language switcher SHALL be visible to
   users until the Hindi copy has passed native-speaker review.
2. ALL strings SHALL live in `web/src/i18n/{en,hi}.json`. Missing Hindi keys SHALL fail the build,
   so the Hindi file stays complete while hidden.
3. Hindi SHALL be reachable only as a preview: with the `?lang=hi` URL parameter, or in a build
   made with `VITE_ENABLE_HINDI=true`. Preview mode SHALL show a "Hindi preview, not reviewed"
   tag and SHALL NOT be remembered across visits.
4. THE switcher SHALL be enabled for everyone only after a native speaker has reviewed `hi.json`,
   including every safety warning, and the review is noted in the PR that turns it on.
5. Amounts SHALL use `Intl.NumberFormat('en-IN')` grouping in all languages.

### Requirement 13: Privacy and security

1. THE app SHALL make no network requests except fetching its own files from the same origin.
   No analytics, ads, third-party scripts, fonts, CDNs or cookies.
2. `index.html` SHALL carry a Content-Security-Policy meta tag limited to `'self'`, plus
   `blob:` for images and `'wasm-unsafe-eval'` for the WebAssembly decoder.
3. THE app SHALL write to the clipboard only after a tap and SHALL never read it.
4. THE site SHALL have a privacy page matching the actual behaviour, in the style of
   `docs/PRIVACY.md`.
5. THE app SHALL never ask for, accept or display a UPI PIN, OTP or bank login.
6. THE footer of every page and the Download page SHALL state: "Independent app, not affiliated
   with NPCI, any bank or the Government of India." The name SwadeshPay SHALL NOT be paired with
   flags, government emblems or NPCI/BHIM marks.

### Requirement 14: Performance

1. Initial JavaScript SHALL be at most 50 KB gzip, excluding the lazily loaded WebAssembly decoder.
2. ON a mid-range Android phone, first load over slow 4G SHALL reach Largest Contentful Paint
   within 2.5 s, and repeat loads from the service worker within 1 s.
3. THE scanner SHALL show a live preview within 1.5 s after permission is granted.

### Requirement 15: Build, CI and deployment

1. `web/` SHALL build with `npm ci && npm run build`. CI SHALL run type-check, lint, unit tests
   (including shared vectors) and a production build on every push and PR.
2. ON push to `main`, a workflow SHALL deploy `web/dist` to GitHub Pages with
   `actions/deploy-pages`. The repo owner enables Pages with source "GitHub Actions" once.
3. Workflow files SHALL use least-privilege `permissions` and pin third-party actions by commit SHA.
4. THE Vite `base` SHALL come from the `VITE_BASE` environment variable, defaulting to `/`. The
   Pages workflow SHALL set `VITE_BASE=/offline-upi-helper/`, so local dev, `vite preview` and
   other hosts work without path changes.

### Requirement 16: Optional link from the Android app

1. WHERE included, THE Android Help screen MAY show the website address as plain, selectable
   text. It SHALL NOT add any permission, network call or browser intent, and the contract
   checker SHALL still pass.

## Out of scope

Moving money, bank linking, balances, collect requests, receipts, bill payments, rewards,
notifications, accounts, cloud sync, analytics, merchant tools, and a Play Store release.
