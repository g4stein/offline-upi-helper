# SwadeshPay Helper

**Scan a UPI QR without mobile data. Open your phone’s dialer for `*99#` when cellular service is available.**

SwadeshPay Helper is an independent Android tool, not a bank, payment processor, UPI app, or official NPCI product, and is not affiliated with or endorsed by NPCI, any bank, or the Government of India. It prepares the details for a manual transfer. It does not move money, enroll a bank account, verify a UPI ID, check a balance, or issue a payment receipt.

## What works

1. **Scan** a standard `upi://pay` QR with the on-device camera, open a local QR image, or enter a UPI ID manually. Scan and review do not need Wi‑Fi or mobile data.
2. **Review** the UPI ID and amount before copying. The name in the QR is only a label. This release only prepares INR amounts up to ₹5,000; your bank or service may apply a lower limit or make the service unavailable.
3. **Copy and open the dialer.** The app puts only the UPI ID on the clipboard when you explicitly ask. If Android clears it, return to the app and copy it again. Android opens the phone app with `*99#` when supported; you choose the bank-linked SIM and tap Call. If the dialer drops the code, type `*99#` yourself.
4. **Complete or cancel in the carrier menu.** Follow the service prompts for Send Money → UPI ID, if offered. Paste or type the ID, enter the amount, and verify the bank-displayed recipient and amount before approving anything. Enter your UPI PIN only in the genuine bank/USSD flow, never in SwadeshPay or at another person's request. Cancel if the recipient cannot be verified.
5. **Check the bank independently.** Opening or closing USSD does not mean payment succeeded. Local history is a record of the details you prepared and any status you marked, not a bank-verified statement.

**No signal?** Scanning and preparation still work, but USSD needs working cellular service. Airplane mode tests scanning only. A working data indicator is neither required nor proof of USSD support.

**Dynamic checkout QR?** Some checkout systems require a reference or signed payment flow. A manual USSD transfer may send money without matching the order. Use the original checkout or an alternative agreed with the merchant; do not treat the handoff as checkout confirmation.

**Timed out, blank screen, or unclear outcome?** Do not retry immediately. Check the bank's official account history first; never rely on a screenshot, an app label, or an isolated message as proof.

## Try it safely

Open **Preview the demo** or import the fictional [practice QR](docs/SwadeshPay-Practice-QR.png). The fictional `demo@invalid` address is review-only: the app will not copy, save or send it to the dialer. Never submit this address in a real payment flow. See the [phone field checklist](docs/FIELD_TEST.md) for a no-payment test. This is a test build, not a Play Store launch.

## Build from source

Open the project folder in Android Studio and let Gradle synchronize. Use JDK 17 and install the Android SDK version specified by the app module. On macOS/Linux, use `./gradlew`; on Windows use `gradlew.bat`.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The debug APK is normally produced at `app/build/outputs/apk/debug/app-debug.apk`. Install only an artifact you trust. A debug APK is for testing; a release requires a separate signing and distribution process. Build tools may download dependencies; the installed app decodes QR codes locally.

## Privacy and scope

- No server, account sign-in, ads, analytics, SMS access, notification reading, or UPI PIN handling.
- Camera access is for scanning only; decoded details stay local unless you explicitly copy or transfer them through the separate carrier flow.
- No silent dialing, accessibility automation, overlay over the PIN screen, or automatic SIM selection. Clipboard paste in a carrier dialog is device-dependent.
- No carrier compatibility, app-store approval, or payment confirmation is implied by a successful APK build.

[Privacy notice](docs/PRIVACY.md) · [Phone field test](docs/FIELD_TEST.md) · [Play release gates](docs/RELEASE.md)

## Official references

- [NPCI: *99# and other mobile-payment milestones](https://www.npci.org.in/who-we-are/milestone)
- [TRAI: 2022 mobile banking USSD tariff order announcement](https://www.trai.gov.in/sites/default/files/2024-08/PR_No.20of2022.pdf#page=1)
- [Android: dialer intent](https://developer.android.com/guide/components/intents-common#Phone)
- [NPCI: UPI 123PAY guidelines](https://www.npci.org.in/uploads/UPI_OC_NO_209_FY_24_25_Guidelines_on_UPI_features_for_UPI_123_Pay_028aef71ad.pdf#page=1). 123PAY is a separate service, not an automatic fallback or proof that a particular SIM supports `*99#`. Get any access number or setup details directly from your bank or NPCI.
