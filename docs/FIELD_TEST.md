# Phone field test

**Do the no-payment pass first.** Start on your own phone with a known test fixture. Never use a stranger's QR or a merchant checkout QR to test. Do not enter a PIN just to check carrier compatibility.

| Step | How to test | Expected |
| --- | --- | --- |
| 1. Offline camera | Turn on airplane mode, ensure Wi-Fi is off, then scan a printed or second-screen fixture with a fictional UPI ID. | The review screen shows details without requesting a network. Nothing is sent. |
| 2. Bad or unexpected QR | Scan a web URL or a non-INR payment fixture. Try an invalid UPI ID and over-₹5,000 amount through manual entry. | A clear validation message; no dialer handoff with invalid details. |
| 3. Permission denied | Deny Camera and return to the home screen. | Manual entry remains usable. |
| 4. Checkout warning | Scan a fictional fixture with a `tr` reference. | Explanation that a manual transfer may not close the merchant's checkout. Do not test with a live order. |
| 5. Dialer only | Exit airplane mode, turn mobile data and Wi-Fi off, leave cellular service on. Verify the selected SIM is bank linked. Use valid review details from a trusted recipient but stop when the Phone app opens. | `*99#` appears, with the trailing `#` intact. Launch alone must not indicate success. |
| 6. Carrier menu | Tap Call on the bank-linked SIM and wait. Cancel before the PIN or any transfer confirmation. | Some devices and combinations may show a carrier menu; record the actual behavior, including any rejection. |
| 7. Paste and cancel | If a Send Money → UPI ID screen exists, check whether the copied, trusted ID can be pasted. Cancel immediately afterward. | Paste may work or be blocked by the dialer/keyboard; rehearse manual entry only if needed. |
| 8. Return / interrupted | Leave the dialer, rotate or background the app, then reopen history. | No success inferred from return or timeout. Local details survive normal navigation as implemented. |
| 9. Alternate SIM and OEM | Repeat steps 5–8 with each eligible linked SIM and device you have permission to use. | Surface differences without claiming coverage. |

Example test-only static payload (do not dial or pay to this ID):

```text
upi://pay?pa=demo%40invalid&pn=Example%20Shop&am=150.00&cu=INR
```

Add `&tr=DEMOORDER123` to test the checkout warning. Keep report screenshots free of real VPAs, phone numbers, OTPs, PINs, balances, and full bank messages.

## Results to record

| Date | Phone / Android / dialer | Carrier + slot | Mobile data off | Scan | Code intact | Menu opened | Paste | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Not run | — | — | — | — | — | — | — | Start with your own phone. |

Try Airtel, Vi, BSNL, and Jio where the device owner already has the relevant service. The number must be registered with the issuing bank. Do not assume an unsupported result proves a national carrier restriction; variants include location, SIM provisioning, calling mode, bank linking, device firmware and dialer. Emulators do not establish live carrier compatibility.

**Optional settlement pilot, separate from software testing:** Only the account holder should choose to make a transfer. If they do, use a trusted recipient, a small amount, informed agreement, and their existing official bank confirmation method. A pending or ambiguous result means check independently before considering another attempt. Do not capture or transmit any PIN or credential. Do not report the app's manually marked status as settlement proof.
