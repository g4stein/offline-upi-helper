# Tasks: SwadeshPay v2

One top-level task per PR, CI green before review. `*` marks optional tasks.
Done in v1 and kept: task "Shared parser vectors" (`testdata/upi-qr-vectors.json`, PR #7).

- [x] 1. Design tokens
  - [x] 1.1 `design/tokens.json` with colours, type, space, radius, motion and contrast pairs. _R2.1_
  - [x] 1.2 `tools/build_tokens.py`: generate `web/src/styles/tokens.css` and Compose `Tokens.kt`,
    `--check` mode for CI, contrast checks for both themes, and its unit tests. _R2.2–R2.4_
  - [x] 1.3 Run `--check` in Android CI. _R2.2_

- [x] 2. Landing page scaffold
  - [x] 2.1 `web/`: Vite + React + TypeScript + Tailwind v4 + shadcn/ui, `VITE_BASE`, pre-render step. _R3.1, R3.6_
  - [x] 2.2 Self-hosted IBM Plex fonts, tokens wired into Tailwind, light and dark themes. _R2, R3.4_
  - [x] 2.3 All sections from R3.2 with final copy, the live phone frame and the footer line. _R1, R3.2, R3.3_
  - [x] 2.4 `web.yml`: typecheck, lint, Pages build, asset base-path check, size budget, no external URLs. _R3.4, R3.5_

- [x] 3. Release and Pages
  - [x] 3.1 `release.yml`: Test Build APK + `.sha256`, contract check, GitHub Release, then `pages.yml`. _R3.2_
  - [x] 3.2 `pages.yml`: `release.json`, build, deploy. Download section reads it. _R3.2, R3.7_
  - [x] 3.3 `docs/RELEASE.md` signing guide with `SWADESHPAY_*` secret names.

- [ ] 4. Android foundation
  - [ ] 4.1 Add Kotlin and Compose to the build, generated `Tokens.kt`, `Theme.kt`, `Type.kt`. _R2_
    Until then the generated `Tokens.kt` is not compiled (no Kotlin plugin) and the Java screens
    use their own colours. Adding only the Kotlin plugin breaks the build, because `Tokens.kt`
    imports Compose.
  - [ ] 4.2 `Payment.kt` passing all shared vectors, then remove `Payment.java`. _R4.4_
  - [ ] 4.3 Update `check_contract.py` for the new tile and widget rules. (PR #15 already scans
    Kotlin sources for the call/USSD bans and the single dial site.)
  - [ ] 4.4 Components: Stamp, LedgerCard, BigButton, AmountField, UpiIdText (Spell out),
    WarningBlock, with previews at font scale 1.0 and 2.0. _R5, R6, R7.1, R7.2_

- [ ] 5. Android screens (one PR per pair)
  - [ ] 5.1 Home and Manual entry. _R4.2_
  - [ ] 5.2 Scan (CameraX + ZXing, guide-box crop, torch, haptic on found) and Upload QR image. _R4.1, R7.4_
  - [ ] 5.3 Review with guards, ₹5,000 notice and Read aloud. _R4.3, R4.4, R7.3_
  - [ ] 5.4 Handoff and `*99#` cheat sheet. _R4.5, R4.6_
  - [ ] 5.5 ReturnCheck, History and monthly summary. _R4.7, R4.8_
  - [ ] 5.6 Settings (Easy view, theme), first-launch Easy view question, About with the footer line. _R1.3, R8_

- [ ] 6. Fast entry points
  - [ ] 6.1 Home-screen shortcut, Quick Settings tile, widget, contract rules for them. _R4.1_
  - [ ] 6.2 Macrobenchmark: cold start to camera ready under 1 s, Home and Review frame timing. _R4.1, R9.2_

- [ ] 7. Quality and release readiness
  - [ ] 7.1 Accessibility Scanner and TalkBack pass on every screen; font scale 200%; inversion and magnification. _R5, R7, R9.3_
  - [ ] 7.2 Screenshot tests for both themes and Easy view.
  - [ ] 7.3 Field test with at least five people from the target groups, results in `docs/FIELD_TEST.md`. _R9.4_
  - [ ] 7.4 Native-speaker review of Hindi, then enable it. Blocked until a reviewer is available. _R11.1_
  - [ ] 7.5* Remotion product video for the landing page, after the license is confirmed.
