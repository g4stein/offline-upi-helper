# Requirements: SwadeshPay v2 (landing page + Android redesign)

## Introduction

SwadeshPay helps people in India prepare a UPI payment when mobile data is weak or missing. It
reads a UPI QR on the phone, checks it for common mistakes and scams, and hands off to the
`*99#` phone menu or to the user's own UPI app. It never moves money itself.

v2 has two parts:

1. **A landing page** on GitHub Pages that explains the app and offers the Android download.
   It has no payment features. Other phones are shown as "coming later", without naming them.
2. **A redesigned Android app**, rebuilt in Kotlin and Jetpack Compose, designed first for
   people who find phones hard to use: older adults, people with low vision or colour-vision
   deficiency, people new to smartphones, and screen-reader users. If it works for them, it
   works for everyone over 18.

The app and the site share one design system so they look and feel like one product.

This spec replaces the v1 web-app spec (in-browser scanner and payment flow). The shared
parser test file `testdata/upi-qr-vectors.json` stays and keeps guarding the Android parser.

### Decisions already made (from the user)

- Name: **SwadeshPay** everywhere. Android package `dev.g4stein.swadeshpay`.
- Hosting: GitHub Pages only. Vercel may be used briefly to check the frontend, never as a host.
- Website: landing page only, Vite + React + Tailwind CSS + shadcn/ui, pre-rendered to static HTML.
- Android: Kotlin + Jetpack Compose + Material 3 with a custom theme.
- Visual direction: "Bahi-khata", based on the ledger books used by Indian shopkeepers.
- APK: GitHub Releases, labelled "Test Build (Debug Signed)" until release signing exists.
- ₹5,000 limit on every route in v1.
- English only at launch. Hindi stays behind a preview flag until a native speaker reviews it.
- **No third-party brand names, logos or watermarks** in the app, on the site, in screenshots,
  videos or store text.

## Research behind these requirements

| Finding | Source | Requirement it drives |
| --- | --- | --- |
| In a study of UPI apps, the main problems were unlabelled controls for screen readers, complex navigation, unclear error messages, missing audio or haptic feedback, and poor support for weak connectivity. | [IJRASET 2026, UPI accessibility](https://www.ijraset.com/research-paper/accessibility-challenges-in-upi-based-mobile-payment-applications) | R5, R6, R7, R8 |
| For older users of payment apps, visual perception (text size, contrast) weighed most, then touch targets and error tolerance. Deep menus caused cognitive fatigue; the study recommends three levels or fewer and voice help. | [Cheng, AHP study of age-friendly payment apps](http://www.aeph.press/uploadfile/202606/675f66f5d45b934.pdf) | R5.1–R5.6, R6.3 |
| A review of 132 studies on apps for adults over 60 found simple navigation, larger text and touch targets, voice interaction and error-tolerant design mattered most. Co-designing with older users improved results. | [Amouzadeh et al. 2025, systematic review](https://pmc.ncbi.nlm.nih.gov/articles/PMC12350549/) | R5, R6, R9.4 |
| For astigmatism and low vision, off-black on off-white reads better than pure black on pure white. Aim for 7:1 contrast for body text and never show state with colour alone. | [Designing for astigmatism](https://guidefari.com/designing-for-astigmatism/) | R5.2, R5.3 |
| Cash-reading apps for blind users speak values aloud and also give countable vibration patterns for noisy places. | [Cash Reader listing](https://apps.apple.com/us/app/cash-reader-blind-money-reader/id1344802905) | R7.3, R7.4 |
| Some payment apps refuse to work while any accessibility service is on, which locks out screen-reader and automation users. | [Public issue tracker repo](https://github.com/gdr1999/gpay-india-accessibility-fix) | R7.6 |
| Fear of fraud, network downtime and low digital literacy among older people remain barriers even where smartphones are common. | [IJIRT, UPI accessibility survey](https://ijirt.org/publishedpaper/IJIRT206951_PAPER.pdf) | R4, R10 |

A search of Reddit and X found no posts specific enough to rely on; the sources above are
studies, accessibility guides and public issue reports. Before release, the app must also be
tested with real older and low-vision users (R9.4).

## Glossary

| Term | Meaning |
| --- | --- |
| UPI ID | Payee address such as `name@bank`. SwadeshPay never verifies it. |
| QR label | The name inside a QR. Anyone who prints the QR chooses it, so it is untrusted. |
| Route | How the payment is handed off: `*99#` menu, the user's UPI app, or Copy. |
| Handoff | Passing details to a route. A handoff is never a payment. |
| Easy view | An app setting with larger text, fewer options per screen and spoken help. |
| Tokens | Shared colour, type, spacing and motion values in `design/tokens.json`. |

## Requirements

### Requirement 1: Brand and naming rules

1. THE app, site, screenshots, videos, store listing and release notes SHALL NOT show any
   third-party company, product or app name, logo or watermark. They SHALL say "your UPI app",
   "your bank", "your mobile network" or "your browser" instead.
2. THE word "Android" MAY appear only where users must know which phones the download is for
   (download button, install steps, system requirement line).
3. THE non-affiliation line SHALL read: "Independent app. Not affiliated with any bank, payment
   network or government body." It SHALL appear in the site footer, the Download section and the
   app's About screen.
4. THE SwadeshPay name SHALL NOT be shown with flags, national emblems or government-style seals.
5. Developer documents (build steps, source links in the README) MAY name tools and official
   sources, but user-facing text SHALL NOT.

### Requirement 2: One design system for app and site

1. Colours, type scale, spacing, corner radius and motion timings SHALL be defined once in
   `design/tokens.json`.
2. A script SHALL generate the site's CSS variables and the app's Compose theme values from that
   file. CI SHALL fail if the generated files are out of date.
3. CI SHALL check every text-and-background pair listed in the tokens file and fail if body text
   is below 7:1, large text below 4.5:1, or borders and focus rings below 3:1, in both themes.
4. Light and dark themes SHALL both use off-white and off-black, never pure `#FFFFFF` text on
   `#000000` or the reverse.
5. THE website SHALL always open in the light theme, whatever the phone's setting. Dark SHALL
   apply only after the user taps the theme toggle, and that choice SHALL be remembered on the
   device. (The Android app follows the phone's setting, with an override in Settings.)

### Requirement 3: Landing page

1. THE site SHALL be a single pre-rendered page at `https://g4stein.github.io/offline-upi-helper/`,
   readable with JavaScript turned off. JavaScript SHALL only add the FAQ accordion, theme toggle
   and copy buttons.
2. Sections, in order:
   1. Hero: one-sentence promise, the **Download for Android** button, and a live phone frame
      showing the real app screens.
   2. "Works with no mobile data": what needs signal and what doesn't.
   3. Three steps: Scan, Check, Pay through `*99#` or your UPI app.
   4. Safety: look-alike UPI ID warning, double-payment guard, scam-note warning, nothing leaves
      the phone.
   5. Made for everyone: big text, spoken UPI ID and amount, screen-reader support, dark theme.
   6. Download: Test Build label, version, date, size, SHA-256 with Copy, install steps, and
      "other phones coming later".
   7. Questions (FAQ) and privacy summary.
   8. Footer: non-affiliation line, privacy link, source code link.
3. THE site SHALL NOT include made-up user counts, ratings, testimonials, partner logos,
   carousels, pop-ups, cookie banners, chat widgets or countdowns.
4. THE site SHALL make no requests to other origins: self-hosted fonts and images, no analytics.
5. THE site SHALL load in under 2.5 s (Largest Contentful Paint) on a mid-range phone over slow
   4G, with at most 60 KB of gzip JavaScript.
6. THE Vite `base` SHALL come from `VITE_BASE`, default `/`, set to `/offline-upi-helper/` in the
   Pages workflow.
7. THE Download section SHALL say the file is for Android phones and that versions for other
   phones are planned. Other phone platforms SHALL NOT be named in page text (R1.1).
8. THE site SHALL describe only what the newest published build does. Features from this spec
   that are not in that build (for example look-alike and scam-note warnings, Read aloud, Easy
   view, the UPI app route) SHALL appear only in a list marked "Coming next", and SHALL move into
   the sections of R3.2 in the same PR that ships them. The phone frame SHALL show the published
   build's screen.

### Requirement 4: Android app features

1. **Fast start.** THE app SHALL offer a "Scan" home-screen shortcut, a Quick Settings tile and a
   small widget. From any of these, the camera SHALL be ready within 1 second on a mid-range phone.
2. **Home.** Up to six saved payees as large tiles (UPI ID first, the user's own label second),
   one large Scan button at the bottom, and Enter UPI ID and Upload QR image as secondary actions.
3. **Review.** UPI ID shown largest, marked "Not verified", with an amount field or read-only QR
   amount and at most one full-size warning.
4. **Safety checks** (same rules as v1): first-time payee, look-alike UPI ID compared to saved
   payees, scam words in the QR note ("refund", "prize", "KYC", "receive money" and similar),
   checkout-QR warning, 24-hour double-payment guard, ₹5,000 limit with the notice "SwadeshPay
   supports payments up to ₹5,000. For larger amounts, open your UPI app directly."
5. **Routes.** `*99#` (opens the dialer, never calls by itself), the user's UPI app (system app
   chooser, original QR forwarded unchanged), and Copy UPI ID. With no data, `*99#` comes first.
6. **`*99#` cheat sheet.** Before dialling, show the UPI ID split into groups of four in a large
   monospace font, the amount, and the usual menu steps, marked "Menus differ by bank".
7. **After a handoff,** ask "What did your bank show?" with Paid, Not paid, Not sure. Never say
   "Payment successful".
8. **History and summary,** stored only on the phone: monthly total and top payees from records
   the user marked Paid, labelled "Based on what you marked. Not a bank statement."

### Requirement 5: Seeing (low vision, colour-vision deficiency, older eyes)

1. Body text SHALL be at least 18 sp by default and never smaller than 16 sp. Amounts SHALL be
   at least 36 sp and UPI IDs at least 22 sp.
2. Body text contrast SHALL be at least 7:1 in both themes (R2.3).
3. No state SHALL rely on colour alone. Every status SHALL combine an icon, a word and a colour
   (for example a tick with "Paid", a warning triangle with "Check this").
4. THE app SHALL follow the system font size up to 200% with no clipped or overlapping text. The
   UPI ID and amount SHALL wrap, never be cut off with "…".
5. THE app SHALL work with system magnification, colour inversion, bold text and high-contrast
   text settings.
6. Decorative ledger lines SHALL never sit behind text and SHALL be hidden in Easy view.

### Requirement 6: Touch and thinking load

1. Primary buttons SHALL be at least 56 dp tall and full width. Every other target SHALL be at
   least 48 × 48 dp, with at least 8 dp between targets.
2. Each screen SHALL have one primary action. Any task SHALL take no more than three screens
   from Home.
3. Every destructive or money-related step SHALL be undoable or confirmed, and errors SHALL say
   what to do next in one sentence, next to the field they belong to.
4. No gesture SHALL be required. Every swipe action SHALL also have a visible button.
5. No action SHALL time out. Toasts SHALL not carry information that is not also on screen.

### Requirement 7: Hearing and feeling (screen reader, voice, haptics)

1. Every control SHALL have a spoken label, role and state, and TalkBack focus order SHALL match
   the visual order.
2. THE UPI ID SHALL be read character by character when the user asks ("Spell out").
3. A **Read aloud** button SHALL speak the payee UPI ID and amount using the phone's on-device
   text-to-speech, with no network use. IF no on-device voice is installed, THE app SHALL say so
   and keep the button disabled.
4. Haptics SHALL use distinct, countable patterns: one short pulse for "QR found", two for
   "Copied", three for a warning. Haptics SHALL be off when the user turns off system touch
   feedback.
5. Important changes (QR found, error, copied) SHALL be announced to screen readers.
6. THE app SHALL work normally while any accessibility service is on. It SHALL NOT detect,
   block or warn about screen readers, magnifiers or automation apps.

### Requirement 8: Easy view

1. Settings SHALL offer **Easy view**: text one step larger, only Scan and saved payees on Home,
   spoken step-by-step help on the `*99#` sheet, and no summary charts.
2. On first launch, THE app SHALL ask once, in one sentence with two large buttons, whether the
   user wants Easy view. The choice SHALL be changeable later.

### Requirement 9: Motion and quality bar

1. Transitions SHALL last 150–250 ms and SHALL be off when system "Remove animations" is on.
2. Scrolling and transitions SHALL hold 60 fps on a mid-range phone, with no dropped frames on
   Home and Review in a Macrobenchmark run.
3. THE app SHALL be checked with the Android Accessibility Scanner and TalkBack before each
   release, with zero unresolved issues.
4. BEFORE public release, at least five people from the target groups (including people over 60
   and at least one screen-reader user) SHALL complete scan → review → `*99#` → cancel on their
   own phone, and the findings SHALL be recorded in `docs/FIELD_TEST.md`.

### Requirement 10: Privacy and security (unchanged from v1, applies to app and site)

1. No server, account, analytics, ads or tracking. The app requests only CAMERA. The site makes
   no third-party requests.
2. The app never asks for, accepts or shows a UPI PIN, OTP or bank login.
3. The clipboard is written only after a tap and never read.
4. All payment details stay on the phone. Uninstall or "Delete all data" removes them.

### Requirement 11: Languages

1. English only at launch. Hindi strings stay complete in the repo and are reachable only through
   a preview flag until a native speaker reviews every safety warning.
2. Amounts use Indian digit grouping (₹1,25,000.00 style) in every language.

## Out of scope

Moving money, bank linking, balances, collect requests, rewards, bill payments, accounts, cloud
sync, an iPhone app, a web-based scanner, and a Play Store release.
