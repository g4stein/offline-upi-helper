# Beta audit and design decisions

## Scope reviewed

- QR decoding and limits: bundled ZXing runs locally. Image import requests local-only documents, bounds decoded image size, and discards results if the user has navigated elsewhere. The camera preview owns no files, is lifecycle-scoped, and only returns decoded text; parsing can reject it before it enters review.
- Input trust: only `upi://pay` is parsed. The parser rejects ambiguous fields, malformed encodings, invalid UPI IDs, non-INR amounts and unsafe control characters. QR labels are unverified; the bank-returned payee name is the relevant checkpoint. Signed/checkout-like QR parameters are not forwarded and require a merchant-acceptance warning.
- Dial and privacy boundary: the app copies the UPI ID only on an explicit action and attempts to open the system-selected default dialer with the fixed `*99#` code. It never dials or selects a SIM itself. The only runtime permission is camera access. No server, PIN input, SMS, notification access, banking credentials, overlay, or silent operation.
- Record truth and retries: the ledger records a dialer handoff, not authorization or settlement. A recent unresolved same-payee/amount entry sends the user to history; a recent reported debit requires an explicit new-transfer decision. This is a local warning, not duplicate-payment protection. Clearing history, manual dialing or a second device bypasses it by design. Check the bank after any ambiguous response.
- Design: one main decision per screen, a sober status vocabulary, a high-contrast native layout, a visible fake demo, labeled fields, insets for system bars/keyboard, and no celebratory success state. [Impeccable](https://github.com/pbakaus/impeccable) informed the critique pass; no web UI framework or unrelated motion tooling is bundled.

## Not verified by compilation/unit tests

Actual camera behavior, narrow-screen and large-font rendering on target devices, dialer parsing or clipboard paste inside carrier dialogs, availability on specific operator/bank/SIM combinations, and any real debit or settlement. An APK signature proves who signed that artifact, not payment readiness. Follow the [field test plan](FIELD_TEST.md) before wider distribution.

## Deliberately deferred

Android overlay, direct carrier dialing, automatic SIM identification, payment status from SMS, unverified voice-call numbers, Play publication and automatic checkout reconciliation. This beta is a preparation tool, not a production payment app.
