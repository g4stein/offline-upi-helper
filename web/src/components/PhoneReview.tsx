import { BadgeCheck, CircleAlert, PhoneCall, Volume2 } from 'lucide-react';
import { Stamp } from '@/components/ui/stamp';

/**
 * The app's Review screen, drawn with the same tokens as the Android app.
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
            <p className="text-small font-semibold text-ink-soft">Check before you pay</p>
            <div className="mt-3 rounded-card border-2 border-rule border-l-[6px] border-l-ledger bg-card p-4">
              <div className="flex flex-wrap items-center gap-2">
                <Stamp tone="warn" icon={<CircleAlert />}>Not verified</Stamp>
              </div>
              {/* Wraps at "@" and "." rather than mid-word, and is never cut off (R5.4). */}
              <p className="mt-3 font-mono text-upi leading-snug [overflow-wrap:anywhere] text-ink">
                sharma.<wbr />general<wbr />@demo
              </p>
              <p className="mt-1 text-small text-ink-soft">Name in QR: Sharma General Store</p>
              <div className="ledger-rule my-4" aria-hidden="true" />
              <p className="text-small text-ink-soft">Amount</p>
              <p className="tabular text-amount font-semibold leading-none text-ink">₹1,250.00</p>
            </div>
            <div className="mt-3 flex items-start gap-2 rounded-control border-2 border-ok bg-card p-3 text-small text-ok">
              <BadgeCheck className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
              <span>You have paid this UPI ID before.</span>
            </div>
            <div className="mt-4 grid gap-2.5" aria-hidden="true">
              <span className="flex min-h-14 items-center justify-center gap-2 rounded-control bg-ledger text-body font-semibold text-on-ledger">
                <PhoneCall className="size-5" /> Pay with *99#
              </span>
              <span className="flex min-h-12 items-center justify-center gap-2 rounded-control border-2 border-rule bg-card text-small font-semibold text-ink">
                <Volume2 className="size-5" /> Read aloud
              </span>
            </div>
          </div>
        </div>
      </div>
      <figcaption className="mt-3 text-center text-small text-ink-soft">
        The Review screen in the app. Example payee, not a real account.
      </figcaption>
    </figure>
  );
}
