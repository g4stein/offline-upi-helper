// The page is static HTML rendered at build time. This is the only script it runs:
// a theme toggle and copy buttons. Everything else works with JavaScript off.
// The page always opens in light; dark is used only after the user picks it.
import '@/styles/index.css';

type Theme = 'light' | 'dark';
const KEY = 'swadeshpay-theme';
const root = document.documentElement;

function saved(): Theme | null {
  try {
    const value = localStorage.getItem(KEY);
    return value === 'light' || value === 'dark' ? value : null;
  } catch {
    return null;
  }
}

function current(): Theme {
  return saved() ?? 'light';
}

function paintToggle(button: HTMLButtonElement) {
  const theme = current();
  button.querySelector('[data-label]')!.textContent = theme === 'dark' ? 'Light theme' : 'Dark theme';
  button.querySelectorAll<SVGElement>('[data-when]').forEach((icon) => {
    icon.style.display = icon.dataset.when === theme ? '' : 'none';
  });
}

const initial = saved();
if (initial) root.dataset.theme = initial;
if (initial === 'dark') document.querySelector('meta[name="theme-color"]')?.setAttribute('content', '#15110D');

document.querySelectorAll<HTMLButtonElement>('[data-theme-toggle]').forEach((button) => {
  button.hidden = false;
  paintToggle(button);
  button.addEventListener('click', () => {
    const next: Theme = current() === 'dark' ? 'light' : 'dark';
    root.dataset.theme = next;
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', next === 'dark' ? '#15110D' : '#F7F1E3');
    try {
      localStorage.setItem(KEY, next);
    } catch {
      // Storage blocked: the change still applies for this visit.
    }
    paintToggle(button);
  });
});

if (navigator.clipboard) {
  document.querySelectorAll<HTMLButtonElement>('[data-copy]').forEach((button) => {
    const label = button.querySelector('[data-label]')!;
    const original = label.textContent ?? 'Copy';
    const status = button.parentElement?.querySelector('[data-copy-status]');
    button.hidden = false;
    button.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(button.dataset.copy ?? '');
        label.textContent = 'Copied';
        if (status) status.textContent = `${original}: copied`;
        window.setTimeout(() => {
          label.textContent = original;
          if (status) status.textContent = '';
        }, 2500);
      } catch {
        if (status) status.textContent = 'Could not copy. Select the text and copy it yourself.';
      }
    });
  });
}
