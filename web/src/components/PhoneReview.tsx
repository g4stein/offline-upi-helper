import { CircleAlert, Copy, PhoneCall, Save } from 'lucide-react';
import { Stamp } from '@/components/ui/stamp';

/**
 * The test build's Review screen, redrawn with the site's tokens. The wording and controls follow
 * MainActivity.showReview(); keep them in step, and show only what the published build has.
 * Real text, not a screenshot: it themes with the page and screen readers can read it.
 */
export function PhoneReview() {
  return (
    <figure className="mx-auto w-full max-w-[min(22rem,100%)]">
      <div className="rounded-[2.75rem] border-2 border-rule bg-ink p-2.5 shadow-[0_24px_48px_-24px_rgb(30_26_22/0.45)]">
        <div className="overflow-hidden rounded-[2.2rem] bg-paper">
          <div className="flex items-center justify-between px-6 pt-3 pb-2 text-small text-ink-soft" aria-hidden="true">
            <span className="tabular font-medium">9:41</span>
            <span className="font-medium">No data · Signal on</span>
          </div>
          <div className="px-5 pb-6">
            <p className="text-body font-semibold text-ink">Review payee</p>
            <p className="mt-1 text-small text-ink-soft">QR details are not proof of identity. Check the bank-returned name.</p>
            <div className="mt-3 rounded-card border-2 border-rule border-l-[6px] border-l-ledger bg-card p-4">
              <div className="flex flex-wrap items-center gap-2">
                <Stamp tone="warn" icon={<CircleAlert />}>Unverified</Stamp>
              </div>
              {/* Wraps at "@" and "." rather than mid-word, and is never cut off (R5.4). */}
              <p className="mt-3 font-mono text-upi leading-snug [overflow-wrap:anywhere] text-ink">
                sharma.<wbr />general<wbr />@demo
              </p>
              <p className="mt-1 text-small text-ink-soft">Sharma General Store · given label</p>
              <div className="ledger-rule my-4" aria-hidden="true" />
              <p className="text-small text-ink-soft">Amount in rupees</p>
              <p className="tabular text-amount font-semibold leading-none text-ink">1250.00</p>
              <p className="mt-2 text-small text-ink-soft">Amount from QR. Enter the same amount in the carrier menu.</p>
            </div>
            <div className="mt-4 grid gap-2.5" aria-hidden="true">
              <span className="flex min-h-14 items-center justify-center gap-2 rounded-control bg-ledger text-body font-semibold text-on-ledger">
                <PhoneCall className="size-5" /> Continue to *99# dialer
              </span>
              <div className="grid grid-cols-2 gap-2.5">
                <span className="flex min-h-12 items-center justify-center gap-2 rounded-control border-2 border-rule bg-card text-small font-semibold text-ink">
                  <Copy className="size-5" /> Copy UPI ID
                </span>
                <span className="flex min-h-12 items-center justify-center gap-2 rounded-control border-2 border-rule bg-card text-small font-semibold text-ink">
                  <Save className="size-5" /> Save payee
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>
      <figcaption className="mt-3 text-center text-small text-ink-soft">
        The test build’s Review screen, redrawn for this page. Example payee, not a real account.
      </figcaption>
    </figure>
  );
}
