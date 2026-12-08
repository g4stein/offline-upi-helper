import type { ReactNode } from 'react';
import {
  Accessibility,
  ChevronDown,
  Contrast,
  Download,
  Eye,
  Fingerprint,
  HandCoins,
  Hand,
  Lock,
  PhoneCall,
  RefreshCcwDot,
  ScanLine,
  ShieldAlert,
  Signal,
  SignalZero,
  Smartphone,
  Type,
  UserRoundSearch,
  Volume2,
  WifiOff,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Stamp } from '@/components/ui/stamp';
import { PhoneReview } from '@/components/PhoneReview';
import { ThemeToggle } from '@/components/ThemeToggle';
import { CopyButton } from '@/components/CopyButton';
import { downloadUrl, release, sourceCode } from '@/lib/release';
import { formatBytes } from '@/lib/utils';

const AFFILIATION = 'Independent app. Not affiliated with any bank, payment network or government body.';

function Section({ id, title, intro, children }: { id: string; title: string; intro?: string; children: ReactNode }) {
  return (
    <section id={id} aria-labelledby={`${id}-title`} className="mx-auto max-w-6xl px-5 py-16 sm:px-8 sm:py-20">
      <h2 id={`${id}-title`} className="text-title font-semibold leading-tight">{title}</h2>
      {intro && <p className="mt-3 text-ink-soft">{intro}</p>}
      <div className="mt-8">{children}</div>
    </section>
  );
}

function Entry({ icon, title, children }: { icon: ReactNode; title: string; children: ReactNode }) {
  return (
    <li className="flex gap-4 rounded-card border-2 border-rule border-l-[6px] border-l-ledger bg-card p-5">
      <span className="mt-0.5 text-ledger [&_svg]:size-7" aria-hidden="true">{icon}</span>
      <div className="min-w-0">
        <h3 className="text-body font-semibold">{title}</h3>
        <p className="mt-1 text-ink-soft">{children}</p>
      </div>
    </li>
  );
}

function DownloadButton({ className }: { className?: string }) {
  return (
    <Button asChild className={className}>
      {/* Before the first build exists, the hero button jumps to the Download section, which says so. */}
      <a href={downloadUrl ?? '#download'} {...(release ? { download: release.assetName } : {})}>
        <Download aria-hidden="true" />
        Download for Android
      </a>
    </Button>
  );
}

const STEPS = [
  { n: '1', icon: <ScanLine />, title: 'Scan', text: 'Point the camera at the shop’s UPI QR. It is read on your phone. Nothing is uploaded.' },
  { n: '2', icon: <UserRoundSearch />, title: 'Check', text: 'See the UPI ID in large letters, hear it read aloud, and get a warning if something looks wrong.' },
  { n: '3', icon: <PhoneCall />, title: 'Pay', text: 'With no data, dial *99# with the details on screen. With data, open your own UPI app.' },
];

const FAQ = [
  {
    q: 'Does SwadeshPay send money?',
    a: 'No. It prepares the details and hands them to the *99# phone menu or to your own UPI app. Your bank moves the money, and you enter your UPI PIN only in your bank’s own screen.',
  },
  {
    q: 'What does *99# need?',
    a: 'Mobile signal and a SIM linked to your bank account. It does not need mobile data or Wi-Fi. Menus and support differ by bank and mobile network.',
  },
  {
    q: 'Is there a limit?',
    a: 'SwadeshPay supports payments up to ₹5,000. For larger amounts, open your UPI app directly. Your bank may set a lower limit.',
  },
  {
    q: 'What happens to my data?',
    a: 'Saved payees and history stay on your phone. There is no account, server, advertising or tracking. Uninstalling the app removes everything.',
  },
  {
    q: 'I opened the dialer but I am not sure it worked. What now?',
    a: 'Do not try again straight away. Check your bank’s transaction history or official messages first. SwadeshPay will remind you if you try to pay the same UPI ID the same amount within a day.',
  },
  {
    q: 'Will it work on other phones?',
    a: 'Not yet. The first version is for Android phones, because they let an app open *99# for you. Versions for other phones are planned.',
  },
];

export function App() {
  return (
    <>
      <a href="#main" className="skip-link rounded-control bg-ledger px-4 py-3 font-semibold text-on-ledger">Skip to content</a>

      <header className="border-b-2 border-rule">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-x-4 gap-y-1 px-5 py-3 sm:px-8">
          <a href="#main" className="flex min-h-12 items-center gap-3 font-semibold no-underline">
            <svg viewBox="0 0 32 32" className="size-9" aria-hidden="true">
              <rect width="32" height="32" rx="8" className="fill-ledger" />
              <path d="M9 7v18" className="stroke-paper" strokeWidth="2" />
              <path d="M13 11h11M13 16h11M13 21h7" className="stroke-paper" strokeWidth="2.4" strokeLinecap="round" />
            </svg>
            <span className="text-body">SwadeshPay</span>
          </a>
          <nav aria-label="Page" className="flex flex-wrap items-center gap-1">
            <a href="#download" className="hidden min-h-12 items-center px-3 font-medium sm:inline-flex">Download</a>
            <a href="#questions" className="hidden min-h-12 items-center px-3 font-medium sm:inline-flex">Questions</a>
            <ThemeToggle />
          </nav>
        </div>
      </header>

      <main id="main">
        <section aria-labelledby="hero-title" className="mx-auto grid max-w-6xl items-center gap-12 px-5 pt-12 pb-16 sm:px-8 md:grid-cols-[1.15fr_1fr] md:pt-20 [&>*]:min-w-0">
          <div>
            <Stamp tone="brand" icon={<WifiOff />}>Works with no mobile data</Stamp>
            <h1 id="hero-title" className="mt-5 text-[2.5rem] leading-[1.08] font-semibold tracking-[-0.015em] sm:text-[3.5rem]">
              Pay with a QR, even when your data is off.
            </h1>
            <p className="mt-5 text-[1.25rem] leading-relaxed text-ink-soft">
              SwadeshPay reads a UPI QR on your phone, checks it for mistakes and scams, then helps you pay
              through *99# or your own UPI app.
            </p>
            <div className="mt-8 flex flex-col gap-3 sm:flex-row sm:items-center">
              <DownloadButton className="w-full sm:w-auto" />
              <Button asChild variant="outline" className="w-full sm:w-auto">
                <a href="#how">See how it works</a>
              </Button>
            </div>
            <p className="mt-4 text-small text-ink-soft">
              Free · Test build for Android 10 and newer · Other phones coming later
            </p>
          </div>
          <PhoneReview />
        </section>

        <div className="ledger-rule mx-auto max-w-6xl" aria-hidden="true" />

        <Section id="offline" title="What works with no mobile data" intro="Most payment apps stop when data drops. SwadeshPay keeps going.">
          <div className="grid gap-4 md:grid-cols-2 [&>*]:min-w-0">
            <div className="rounded-card border-2 border-rule bg-card p-6">
              <Stamp tone="ok" icon={<SignalZero />}>No data, no signal</Stamp>
              <ul className="mt-4 grid gap-2">
                <li>Scan a QR or open a saved QR picture</li>
                <li>Check the UPI ID, amount and warnings</li>
                <li>Save payees and look at your history</li>
              </ul>
            </div>
            <div className="rounded-card border-2 border-rule bg-card p-6">
              <Stamp tone="brand" icon={<Signal />}>Needs mobile signal</Stamp>
              <ul className="mt-4 grid gap-2">
                <li>Paying through the *99# phone menu</li>
                <li>A SIM linked to your bank account</li>
                <li>Opening your UPI app also needs data</li>
              </ul>
            </div>
          </div>
        </Section>

        <Section id="how" title="Three steps, one screen each">
          <ol className="grid gap-4 md:grid-cols-3 [&>*]:min-w-0">
            {STEPS.map((s) => (
              <li key={s.n} className="rounded-card border-2 border-rule bg-card p-6">
                <div className="flex items-center gap-3">
                  <span className="tabular flex size-11 items-center justify-center rounded-full bg-ledger font-semibold text-on-ledger" aria-hidden="true">{s.n}</span>
                  <span className="text-ledger [&_svg]:size-7" aria-hidden="true">{s.icon}</span>
                </div>
                <h3 className="mt-4 text-body font-semibold"><span className="sr-only">Step {s.n}: </span>{s.title}</h3>
                <p className="mt-1 text-ink-soft">{s.text}</p>
              </li>
            ))}
          </ol>
        </Section>

        <Section id="safety" title="Stops the mistakes that cost money" intro="Checks run on your phone before anything is handed to your bank.">
          <ul className="grid gap-4 md:grid-cols-2 [&>*]:min-w-0">
            <Entry icon={<UserRoundSearch />} title="Look-alike UPI IDs">
              If a UPI ID is one letter off from someone you’ve saved, you see both side by side before you go on.
            </Entry>
            <Entry icon={<RefreshCcwDot />} title="No accidental double payment">
              Tried to pay the same UPI ID the same amount today? You’re asked to check your bank first.
            </Entry>
            <Entry icon={<ShieldAlert />} title="Scam notes flagged">
              QR notes about refunds, prizes or KYC trigger a reminder: you never pay or enter a PIN to receive money.
            </Entry>
            <Entry icon={<Lock />} title="Nothing leaves your phone">
              No account and no server. The app asks for the camera and nothing else, and never sees your PIN.
            </Entry>
          </ul>
        </Section>

        <Section id="everyone" title="Made for every eye and every hand" intro="Designed first for people who find phones hard to use. That makes it easier for everyone.">
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 [&>*]:min-w-0">
            <Entry icon={<Type />} title="Big, clear text">Large type by default, and it grows with your phone’s text size up to double without cutting anything off.</Entry>
            <Entry icon={<Contrast />} title="Strong contrast">Text is at least seven times darker than its background, in light and dark themes.</Entry>
            <Entry icon={<Eye />} title="Never colour alone">Every status has an icon and a word, so it reads the same with colour-blindness.</Entry>
            <Entry icon={<Volume2 />} title="Hear the details">Read aloud speaks the UPI ID and amount using your phone’s own voice, without data.</Entry>
            <Entry icon={<Hand />} title="Big buttons, no gestures">Large buttons, nothing needs a swipe, and nothing times out.</Entry>
            <Entry icon={<Accessibility />} title="Screen readers welcome">Every button is labelled for screen readers, and the app works with any accessibility setting turned on.</Entry>
          </ul>
        </Section>

        <section id="download" aria-labelledby="download-title" className="border-y-2 border-rule bg-card">
          <div className="mx-auto grid max-w-6xl gap-10 px-5 py-16 sm:px-8 md:grid-cols-[1.2fr_1fr] [&>*]:min-w-0">
            <div>
              <h2 id="download-title" className="text-title font-semibold">Download for Android</h2>
              {release ? (
                <>
                  <div className="mt-4 flex flex-wrap gap-2">
                    <Stamp tone="warn" icon={<Fingerprint />}>{release.label}</Stamp>
                    <Stamp icon={<Smartphone />}>Android 10 and newer</Stamp>
                  </div>
                  <dl className="mt-6 grid grid-cols-[auto_1fr] gap-x-6 gap-y-2">
                    <dt className="text-ink-soft">Version</dt><dd className="tabular font-medium">{release.tag}</dd>
                    <dt className="text-ink-soft">Released</dt><dd className="tabular font-medium">{release.date}</dd>
                    <dt className="text-ink-soft">Size</dt><dd className="tabular font-medium">{formatBytes(release.sizeBytes)}</dd>
                  </dl>
                  <div className="mt-6">
                    <DownloadButton className="w-full sm:w-auto" />
                  </div>
                  <div className="mt-6 rounded-control border-2 border-rule bg-paper p-4">
                    <p className="text-small font-semibold">SHA-256 checksum</p>
                    <p className="mt-1 break-all font-mono text-small text-ink">{release.sha256}</p>
                    <div className="mt-3"><CopyButton value={release.sha256} label="Copy checksum" /></div>
                  </div>
                </>
              ) : (
                <div className="mt-4 rounded-control border-2 border-warn bg-warn-paper p-4 text-warn">
                  <p className="font-semibold">No Android build is published yet.</p>
                  <p className="mt-1">The first test build will appear here as soon as it is ready.</p>
                </div>
              )}
              <p className="mt-6 text-small text-ink-soft">
                This is a test build for checking the app, not a store release. Each test build may need the
                previous one uninstalled first.
              </p>
            </div>
            <div>
              <h3 className="text-body font-semibold">How to install</h3>
              <ol className="mt-4 grid gap-3">
                {[
                  'Tap Download on your Android phone.',
                  'Open the file. If asked, allow your browser to install apps.',
                  'Tap Install, then open SwadeshPay.',
                ].map((t, i) => (
                  <li key={t} className="flex gap-3">
                    <span className="tabular flex size-8 shrink-0 items-center justify-center rounded-full border-2 border-ledger font-semibold text-ledger" aria-hidden="true">{i + 1}</span>
                    <span>{t}</span>
                  </li>
                ))}
              </ol>
              <p className="mt-6 rounded-control border-2 border-rule p-4 text-small text-ink-soft">
                On another phone or a computer? The download is for Android phones. Versions for other phones are planned.
              </p>
            </div>
          </div>
        </section>

        <Section id="questions" title="Questions">
          <div className="grid gap-3">
            {FAQ.map((f) => (
              <details key={f.q} className="group rounded-card border-2 border-rule bg-card">
                <summary className="flex min-h-14 items-center justify-between gap-4 px-5 py-3 font-semibold">
                  <span>{f.q}</span>
                  <ChevronDown className="faq-chevron size-6 shrink-0 text-ink-soft" aria-hidden="true" />
                </summary>
                <p className="px-5 pb-5 text-ink-soft">{f.a}</p>
              </details>
            ))}
          </div>
        </Section>
      </main>

      <footer className="border-t-2 border-rule">
        <div className="mx-auto grid max-w-6xl gap-4 px-5 py-10 text-small text-ink-soft sm:px-8">
          <p className="flex items-start gap-2 font-medium text-ink">
            <HandCoins className="mt-0.5 size-5 shrink-0 text-ledger" aria-hidden="true" />
            {AFFILIATION}
          </p>
          <p>SwadeshPay never asks for your UPI PIN, OTP or bank password. If anyone does, it is not us.</p>
          {sourceCode && (
            <p><a className="inline-flex min-h-12 items-center font-medium text-ink underline" href={sourceCode}>Source code</a></p>
          )}
        </div>
      </footer>
    </>
  );
}
