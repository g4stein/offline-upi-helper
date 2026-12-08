# SwadeshPay Helper privacy notice

This notice describes the independent Android helper's test build. It is not the privacy policy of your bank, carrier, phone manufacturer, or keyboard.

- **Camera.** The app uses the Android camera permission when you choose to scan. Image frames are processed on-device to find a QR; the app does not retain photos or upload frames.
- **Payment details.** A QR can include a UPI ID, a payee label, amount, note, or checkout reference. The app parses these on the device. Saved payees and preparation history are device-local. Payment details may still be personal, even when there is no server.
- **Clipboard.** The app copies the payee's UPI ID only when you ask it to. The system clipboard is not private app storage; Android or your keyboard may show its contents, and platform behavior varies. Do not paste it into the wrong app. Clear it using your device controls if needed.
- **Dialer.** The app hands the system dialer only the `*99#` code. The VPA and amount are not part of the dialer link. Any later data you enter into a carrier session is handled by the phone system, carrier, and participating bank. This app does not see that session.
- **Status.** The app does not read SMS or notifications, balances, contacts, SIM identifiers, bank credentials, or UPI PINs. It cannot independently verify settlement. Any manual status is a record of what you entered.
- **Backend and tracking.** This build has no developer-operated backend, account creation, analytics, or advertising. Distribution services and Android may independently process your device data under their own policies.
- **Deletion.** For a complete local reset, use Android Settings → Apps → SwadeshPay Helper → Storage → Clear storage, or uninstall the app. Clearing app storage does not clear the system clipboard or your bank's records. This is not a substitute for retaining official bank records.

Before public distribution, replace this repository notice with a source-matched, publisher-attributed privacy notice and publish a stable public URL. Audit the exact release artifact rather than relying on this draft.
