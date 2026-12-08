# Tasks: SwadeshPay Web

These tasks depend on Android PRs #1–#4 and the package-rename PR being merged first, because the
shared vectors use the new parser rules and the `dev.g4stein.swadeshpay` package.

Each top-level task is one PR, with CI green before review. `*` marks optional tasks.
References such as _R3.2_ point to [requirements.md](requirements.md).

- [ ] 1. Shared parser vectors
  - [ ] 1.1 Create `testdata/upi-qr-vectors.json` covering every case in `PaymentTest.java`,
    plus printed-QR shapes, empty or zero `am`, empty `cu`, and checkout fields. _R3.2_
  - [ ] 1.2 Add `SharedVectorsTest.java`, the `upiVectors` system property and the
    `org.json:json` test dependency in `app/build.gradle`. _R3.3_
  - [ ] 1.3 Add `testdata/**` to the Android CI trigger. _R3.3_

- [ ] 2. Web project scaffold
  - [ ] 2.1 Create the `web/` Vite + TypeScript + Preact project with strict `tsconfig`, ESLint
    and npm scripts (`dev`, `build`, `typecheck`, `lint`, `test`). _R15.1_
  - [ ] 2.2 Read `base` from `VITE_BASE` (default `/`), use `import.meta.env.BASE_URL` for
    runtime paths, and add the hash router and the frame check. _R1.2, R1.5, R15.4_
  - [ ] 2.3 Put the CSP meta tag in `index.html` and use no inline scripts or styles. _R13.2_
  - [ ] 2.4 Add `web.yml`: typecheck, lint, test, a build with `VITE_BASE=/offline-upi-helper/`
    and the asset base-path check, with actions pinned by SHA and least-privilege permissions. _R15.1, R15.3, R15.4_

- [ ] 3. Core logic
  - [ ] 3.1 `core/upi.ts` and `core/amount.ts`: port `Payment.java`, passing all shared vectors. _R3.1, R3.3_
  - [ ] 3.2 `core/guards.ts`: retry guard (same boundaries as `HandoffRecencyTest`),
    first-time payee, look-alike, scam words. _R4.4–R4.7_
  - [ ] 3.3 `core/links.ts`: UPI-app link rules (signed QR untouched, amount append), manual
    link encoding, `tel:*99%23`, and the iOS scheme table behind a "confirmed" flag. _R5.1–R5.3, R5.6, R6.1_
  - [ ] 3.4 `core/platform.ts`: OS, in-app browser and standalone detection, with UA fixture tests. _R5.6, R5.8_

- [ ] 4. Storage
  - [ ] 4.1 `store/db.ts` IndexedDB wrapper, and `payees.ts`, `history.ts`, `prefs.ts` with the
    30/50 caps and the own-label rule. _R8.1–R8.3_
  - [ ] 4.2 Call `navigator.storage.persist()` after the first save, add a private-mode
    fallback, and implement Delete all data. _R8.6_

- [ ] 5. Design system and languages
  - [ ] 5.1 `ui/tokens.css` (light and dark), `base.css`, self-hosted Plex woff2 subsets,
    tabular numbers. _R10.1, R10.2_
  - [ ] 5.2 Components: Button, Field (amount with en-IN formatting), Card, Banner, Sheet
    (focus trap), Toast (live region), Icon set. _R10.3, R10.4, R11.1–R11.3_
  - [ ] 5.3 i18n: `en.json`, `hi.json`, `t()`, and a key-parity build check. English only by
    default. Hindi only through `?lang=hi` (not saved) or `VITE_ENABLE_HINDI=true`, with a
    "Hindi preview, not reviewed" tag. _R12.1–R12.3, R12.5_

- [ ] 6. Screens: Home, Manual, Review
  - [ ] 6.1 Home: status line, saved-payee tiles, bottom primary actions, menu. _R2.1, R7.1_
  - [ ] 6.2 Manual entry and Paste QR text (no clipboard reads). _R2.9_
  - [ ] 6.3 Review: UPI ID card, Spell out, amount, banner priority, checkout confirmation, and
    the ₹5,000 notice that points larger payments to the user's UPI app. _R4.1–R4.9, R11.4_

- [ ] 7. Handoff and return
  - [ ] 7.1 Handoff sheet with signal-aware ordering and all three routes. _R7.2, R7.3_
  - [ ] 7.2 UPI-app route: Android link, Copy fallback note, 1.5 s no-app fallback,
    in-app-browser hint. _R5.1–R5.5, R5.8_
  - [ ] 7.3 iOS route: Copy first, confirmed app buttons only. _R5.6_
  - [ ] 7.4 `*99#` cheat sheet: grouped UPI ID, amount, steps, Dial (Android) or type by hand (iOS). _R6.1–R6.5_
  - [ ] 7.5 ReturnCheck, History with status editing, monthly summary, Saved payees. _R5.7, R8.4, R8.5_

- [ ] 8. Scanner
  - [ ] 8.1 `scan/camera.ts`: rear camera, torch, track cleanup on hide, leave and result. _R2.2, R2.4, R2.6_
  - [ ] 8.2 `scan/detector.ts`: native `BarcodeDetector`, with a lazy `barcode-detector`
    ponyfill and its wasm loaded from our own origin. _R2.5_
  - [ ] 8.3 `scan/crop.ts`: decode inside the guide box only, with unit tests for `object-fit: cover`. _R2.3_
  - [ ] 8.4 Upload QR image: downscale to 2 MP, never stored. Permission-denied path. _R2.7, R2.8_

- [ ] 9. Offline app and device checks
  - [ ] 9.1 `vite-plugin-pwa`: manifest under the base path, precache including the wasm,
    prompt-style update banner limited to safe screens. _R1.1–R1.3_
  - [ ] 9.2 Install offer after the first review, and iOS Add to Home Screen steps. _R1.4_
  - [ ] 9.3 Device test: confirm or reject each iOS app scheme (PhonePe, Google Pay, Paytm,
    BHIM) on a real iPhone, enabling only confirmed buttons, check the
    `upi://` behaviour with a merchant QR and with a personal VPA on Android, and record the
    results in `docs/FIELD_TEST.md`. _R5.4, R5.6_

- [ ] 10. Android download, release and Pages
  - [ ] 10.1 `release.yml`: tag/version check, debug or release build depending on secrets,
    stable asset name, `.sha256`, APK contract check, GitHub Release, then call `pages.yml`. _R9.2, R9.6_
  - [ ] 10.2 `pages.yml`: write `release.json` from the latest release, build, deploy with
    `actions/deploy-pages`. _R9.3, R15.2_
  - [ ] 10.3 Download screen: Test Build label, version, date, size, SHA-256 with Copy, check
    command, install steps, iOS/desktop message. _R9.1–R9.5_
  - [ ] 10.4 `docs/RELEASE.md` signing guide, and an env-driven release `signingConfig` in
    `app/build.gradle` that is inactive without secrets. _R9.7_

- [ ] 11. Help, privacy and docs
  - [ ] 11.1 Help (in-app guide, Safari storage note) and a Privacy page matching actual behaviour. _R13.4, R4.6_
  - [ ] 11.2 Update `README.md` with the web app link, how to build `web/`, and the download page. _R15.1_
  - [ ] 11.3* Android Help: plain selectable text with the website address, with no
    permission or intent, and the contract checker still passing. _R16.1_

- [ ] 12. Quality pass
  - [ ] 12.1 Accessibility check (keyboard, TalkBack, VoiceOver, contrast in both themes) and fixes. _R11_
  - [ ] 12.2 Performance check: bundle budget in CI, LCP on a mid-range Android phone. _R14_
  - [ ] 12.3* Playwright smoke test (home → manual → review → handoff) in CI.
  - [ ] 12.4* Lighthouse CI budget.
  - [ ] 12.5 Native-speaker review of `hi.json`, including every safety warning, then a PR that
    sets `VITE_ENABLE_HINDI=true` in `pages.yml` and names the reviewer. Blocked until a
    reviewer is available. _R12.4_
