# Release gates

The debug build is for field testing, not a representation of Play approval, regulatory clearance, or universal compatibility.

1. **Device test.** Complete the no-payment checklist in [FIELD_TEST.md](FIELD_TEST.md). Require at least a real end-to-end scan → review → copy → dialer → carrier menu → cancel on a compatible bank-linked SIM before making any compatibility claim. Record exact phone, OS, dialer and carrier. Until then say “supports scanning offline; `*99#` availability must be tested.”
2. **Protect user decisions.** Show “Open `*99#` dialer,” not “Pay” or “Payment successful.” Treat QR names as unverified. Never draw an overlay over PIN entry, infer settlement from a dialer close, add silent routing via permissions, or parse SMS/notifications in the background.
3. **Artifact review.** Run the Android verification workflow, then check the release logs, debug flags, and that actual local data and clipboard behavior match the privacy notice.
4. **Signing.** Generate a release signing key outside this repo. Keep it and any passwords out of Git and CI logs. Build and verify an Android App Bundle for Play if distributing there. Store a signing/backup and ownership recovery plan with the publisher.
5. **Policy and listing.** Since Aug 31, 2026, new apps and updates must target Android 16 (API 36) or higher; this build targets 36. On an Android 16 phone, check that system Back returns to Home from every inner screen and that scanning works in landscape on a tablet or foldable, where the portrait lock is ignored. Re-check target API and testing requirements in the actual Play Console, complete the financial features declaration and Data safety section accurately, and publish a stable privacy notice with the publisher's identity and support channel. Use an independent app name, icon and listing; no NPCI, BHIM, bank, or government endorsement. Play listing language, screenshots and declarations must match the artifact. Check whether the proposed distribution needs regulator, bank or NPCI input before a public payment-adjacent launch; this repo is not a legal determination.
6. **No paid unlock in this test build.** If adding digital in-app upgrades, check the Play billing policy separately. Never route payment for app unlocks through this USSD helper.
7. **Go/no-go.** Pause distribution if VPA paste is unreliable without adequate manual guidance, device claims remain unverified, return from dialer is confused with settlement, or any sensitive permission appears unexpectedly.

## Publishing a build

1. Set `versionName` and raise `versionCode` in `app/build.gradle`, merge to `main`. The release workflow stops if `versionCode` is not higher than in the previous tag.
2. Push a matching tag, for example `git tag v0.1.0 && git push origin v0.1.0`. The tag must equal `v` + `versionName`, or the workflow stops.
3. `release.yml` runs tests and lint, builds the APK, checks the APK contract, writes `<apk>.sha256`, and creates the GitHub Release. It then starts `pages.yml` on `main`, which rebuilds the website with the new version, size and checksum.

Without signing secrets the build is **Test Build (Debug Signed)**: published as `SwadeshPay-test-debug.apk`, marked as a pre-release. Each CI run signs with a new debug key, so testers may need to uninstall the previous test build first. Debug builds are also debuggable: anyone with USB debugging access to the phone can read the app's saved payees and history. Turn on release signing (below) before sharing the download widely.

## Turning on release signing

Do this once, on your own computer, never in this repository.

1. Create the key (pick a strong password and write it down offline):

   ```sh
   keytool -genkeypair -v -keystore swadeshpay-release.jks -keyalg RSA -keysize 4096 \
     -validity 10000 -alias swadeshpay
   ```

2. Make two offline backups of `swadeshpay-release.jks` and its passwords. If the key is lost, installed apps can't be updated; users would have to uninstall and lose their saved payees and history.
3. In GitHub: **Settings → Secrets and variables → Actions → New repository secret**, add:

   | Secret | Value |
   | --- | --- |
   | `SWADESHPAY_KEYSTORE_BASE64` | output of `base64 -w0 swadeshpay-release.jks` (macOS: `base64 -i swadeshpay-release.jks`) |
   | `SWADESHPAY_KEYSTORE_PASSWORD` | keystore password |
   | `SWADESHPAY_KEY_ALIAS` | `swadeshpay` |
   | `SWADESHPAY_KEY_PASSWORD` | key password |

4. The next tag builds `SwadeshPay-vX.Y.Z.apk` signed with this key, labelled **Release**, not marked as a pre-release. The website label changes on its own.
5. Users must uninstall the test build once before installing the first release-signed build, because the signing key changes.

`app/build.gradle` reads these values from environment variables only when all four are set, so local and CI debug builds are unaffected. The keystore is written to the runner's temporary folder and deleted after the build. For a store release, use that store's app signing and keep this key as the upload key.

References: [Financial features declaration](https://support.google.com/googleplay/android-developer/answer/13849271?hl=en-GB) · [Google Play Data safety](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en) · [Google Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en) · [Google Play Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738?hl=en)
